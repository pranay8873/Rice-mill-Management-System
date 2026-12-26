package com.ricemill.management.security.config;

import com.ricemill.management.security.entity.User;
import com.ricemill.management.security.enums.RoleName;
import com.ricemill.management.security.repository.RefreshTokenRepository;
import com.ricemill.management.security.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.CommandLineRunner;
import org.springframework.core.annotation.Order;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.Locale;
import java.util.regex.Pattern;

/**
 * One-time, environment-gated CLI recovery runner for the legacy seeded ADMIN account
 * ({@code username='admin'}, {@code email='admin@ricemill.local'}, {@code phone_number IS NULL}).
 *
 * <p>There is intentionally NO public HTTP endpoint for recovering or overwriting an
 * existing administrator. This runner is strictly disabled unless the operator starts
 * the backend process with {@code RECOVER_LEGACY_ADMIN=true} and supplies all required
 * owner credential environment variables.
 *
 * <p>Safety guarantees:
 * <ul>
 *   <li>Does nothing by default ({@code enabled=false}).</li>
 *   <li>Never deletes the user row or any business records.</li>
 *   <li>Only updates the exact unmigrated legacy row where {@code username='admin'},
 *       {@code email='admin@ricemill.local'}, and {@code phone_number IS NULL}.</li>
 *   <li>Validates email, phone number, password length, and uniqueness constraints.</li>
 *   <li>Hashes the new password with BCrypt, increments {@code tokenVersion}, and revokes
 *       all existing refresh tokens.</li>
 *   <li>Never logs plaintext passwords.</li>
 * </ul>
 */
@Slf4j
@Component
@Order(2)
@RequiredArgsConstructor
public class LegacyAdminRecoveryRunner implements CommandLineRunner {

    private static final String LEGACY_USERNAME = "admin";
    private static final String LEGACY_EMAIL = "admin@ricemill.local";
    private static final Pattern EMAIL_PATTERN = Pattern.compile("^[^@\\s]+@[^@\\s]+\\.[^@\\s]+$");
    private static final Pattern PHONE_PATTERN = Pattern.compile("^\\+?[0-9]{8,19}$");

    private final UserRepository userRepository;
    private final RefreshTokenRepository refreshTokenRepository;
    private final PasswordEncoder passwordEncoder;

    @Value("${app.security.legacy-admin-recovery.enabled:false}")
    private boolean enabled;

    @Value("${app.security.legacy-admin-recovery.full-name:}")
    private String fullName;

    @Value("${app.security.legacy-admin-recovery.username:}")
    private String newUsername;

    @Value("${app.security.legacy-admin-recovery.email:}")
    private String newEmail;

    @Value("${app.security.legacy-admin-recovery.phone-number:}")
    private String newPhoneNumber;

    @Value("${app.security.legacy-admin-recovery.password:}")
    private String newPassword;

    @Override
    @Transactional
    public void run(String... args) {
        if (!enabled) {
            return;
        }

        boolean executed = recoverIfEligible(fullName, newUsername, newEmail, newPhoneNumber, newPassword);
        if (executed) {
            log.info("Legacy ADMIN recovery completed successfully. Unset RECOVER_LEGACY_ADMIN and credential env vars before next restart.");
        }
    }

    /**
     * Performs the guarded legacy admin credential initialization.
     * Exposed package-friendly / public for isolated unit & integration tests.
     */
    @Transactional
    public boolean recoverIfEligible(String targetFullName,
                                     String targetUsername,
                                     String targetEmail,
                                     String targetPhone,
                                     String targetPassword) {

        User legacyAdmin = userRepository.findByUsername(LEGACY_USERNAME).orElse(null);
        if (legacyAdmin == null) {
            log.warn("Legacy ADMIN recovery skipped: no user with username '{}' found.", LEGACY_USERNAME);
            return false;
        }

        boolean isAdmin = legacyAdmin.getRoles().stream()
                .anyMatch(r -> r.getName() == RoleName.ADMIN);
        if (!isAdmin) {
            log.warn("Legacy ADMIN recovery aborted: '{}' does not hold ADMIN role.", LEGACY_USERNAME);
            return false;
        }

        if (!LEGACY_EMAIL.equalsIgnoreCase(legacyAdmin.getEmail()) || legacyAdmin.getPhoneNumber() != null) {
            log.warn("Legacy ADMIN recovery skipped: account '{}' has already been initialized/migrated.", LEGACY_USERNAME);
            return false;
        }

        String cleanedFullName = targetFullName == null ? "" : targetFullName.trim().replaceAll("\\s+", " ");
        String cleanedUsername = targetUsername == null ? "" : targetUsername.trim();
        String cleanedEmail = targetEmail == null ? "" : targetEmail.trim().toLowerCase(Locale.ROOT);
        String cleanedPhone = targetPhone == null ? "" : targetPhone.trim().replaceAll("[\\s-]+", "");

        if (cleanedFullName.length() < 2 || cleanedFullName.length() > 100) {
            throw new IllegalArgumentException("LEGACY_ADMIN_FULL_NAME must be between 2 and 100 characters.");
        }
        if (cleanedUsername.length() < 3 || cleanedUsername.length() > 50) {
            throw new IllegalArgumentException("LEGACY_ADMIN_USERNAME must be between 3 and 50 characters.");
        }
        if (!EMAIL_PATTERN.matcher(cleanedEmail).matches()) {
            throw new IllegalArgumentException("LEGACY_ADMIN_EMAIL must be a valid email address.");
        }
        if (!PHONE_PATTERN.matcher(cleanedPhone).matches()) {
            throw new IllegalArgumentException("LEGACY_ADMIN_PHONE must be a valid phone number (8 to 20 digits, optional leading +).");
        }
        if (targetPassword == null || targetPassword.length() < 8 || targetPassword.length() > 128) {
            throw new IllegalArgumentException("LEGACY_ADMIN_PASSWORD must be between 8 and 128 characters.");
        }

        // Enforce uniqueness against OTHER user rows
        userRepository.findByUsername(cleanedUsername).ifPresent(existing -> {
            if (!existing.getId().equals(legacyAdmin.getId())) {
                throw new IllegalArgumentException("LEGACY_ADMIN_USERNAME is already used by another account.");
            }
        });
        userRepository.findByEmail(cleanedEmail).ifPresent(existing -> {
            if (!existing.getId().equals(legacyAdmin.getId())) {
                throw new IllegalArgumentException("LEGACY_ADMIN_EMAIL is already used by another account.");
            }
        });
        userRepository.findByPhoneNumber(cleanedPhone).ifPresent(existing -> {
            if (!existing.getId().equals(legacyAdmin.getId())) {
                throw new IllegalArgumentException("LEGACY_ADMIN_PHONE is already used by another account.");
            }
        });

        legacyAdmin.setFullName(cleanedFullName);
        legacyAdmin.setUsername(cleanedUsername);
        legacyAdmin.setEmail(cleanedEmail);
        legacyAdmin.setPhoneNumber(cleanedPhone);
        legacyAdmin.setPasswordHash(passwordEncoder.encode(targetPassword));
        legacyAdmin.setIsActive(true);
        legacyAdmin.setPasswordChangedAt(LocalDateTime.now());
        long currentVersion = legacyAdmin.getTokenVersion() != null ? legacyAdmin.getTokenVersion() : 0L;
        legacyAdmin.setTokenVersion(currentVersion + 1L);

        userRepository.saveAndFlush(legacyAdmin);
        refreshTokenRepository.revokeAllForUserById(legacyAdmin.getId());

        return true;
    }
}
