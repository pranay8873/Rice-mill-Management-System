package com.ricemill.management.security.service;

import com.ricemill.management.security.entity.Role;
import com.ricemill.management.security.entity.User;
import com.ricemill.management.security.enums.RoleName;
import com.ricemill.management.security.repository.RoleRepository;
import com.ricemill.management.security.repository.UserRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.Set;

/**
 * Service for first-time bootstrap administrator registration.
 *
 * <p>The setup key is read from {@code app.security.admin-setup-key} (backed by
 * the {@code ADMIN_SETUP_KEY} environment variable). The endpoint is permanently
 * disabled once an ADMIN user exists.
 *
 * <p>Concurrency protection relies on TWO database-backed mechanisms:
 * <ol>
 *   <li>A pessimistic write lock ({@code SELECT ... FOR UPDATE}) on the ADMIN
 *       role row, acquired before any read or write on the users table. This
 *       serializes concurrent bootstrap requests across JVM instances and across
 *       application restarts, and does not depend on in-memory or JVM-local state.</li>
 *   <li>{@code SERIALIZABLE} transaction isolation as defense-in-depth.</li>
 * </ol>
 */
@Service
public class BootstrapAdminService {

    private static final String SETUP_KEY_PROPERTY = "app.security.admin-setup-key";

    private final UserRepository userRepository;
    private final RoleRepository roleRepository;
    private final PasswordEncoder passwordEncoder;

    @Value("${" + SETUP_KEY_PROPERTY + ":}")
    private String configuredSetupKey;

    public BootstrapAdminService(UserRepository userRepository,
                                RoleRepository roleRepository,
                                PasswordEncoder passwordEncoder) {
        this.userRepository = userRepository;
        this.roleRepository = roleRepository;
        this.passwordEncoder = passwordEncoder;
    }

    /**
     * Check whether an ADMIN account already exists.
     *
     * @return {@code true} if at least one ADMIN user exists
     */
    @Transactional(readOnly = true)
    public boolean adminExists() {
        // Block bootstrap permanently once ANY admin has been registered,
        // regardless of active status, so deactivating an admin cannot reopen
        // the bootstrap window.
        return userRepository.findAll().stream()
                .anyMatch(u -> u.getRoles().stream().anyMatch(r -> r.getName() == RoleName.ADMIN));
    }

    /**
     * Create the first ADMIN user using the provided setup key.
     *
     * @param setupKey   the developer-provided setup key
     * @param username   desired username
     * @param password   desired password (will be BCrypt-hashed)
     * @param email      desired email
     * @param fullName   desired full name
     * @return the created {@link User}
     * @throws IllegalStateException    if setup key is not configured or an admin already exists
     * @throws SecurityException       if the supplied setup key is invalid
     * @throws IllegalArgumentException if username or email already exists
     */
    @Transactional(isolation = Isolation.SERIALIZABLE)
    public User createBootstrapAdmin(String setupKey, String username, String password,
                                     String email, String fullName) {

        // 1. Validate setup key is configured
        if (configuredSetupKey == null || configuredSetupKey.isBlank()) {
            throw new IllegalStateException("Setup key is not configured.");
        }

        // 2. Constant-time comparison of setup key
        if (!constantTimeEquals(configuredSetupKey, setupKey)) {
            throw new SecurityException("Invalid setup key.");
        }

        // 3. Acquire a database-level pessimistic write lock on the ADMIN role row.
        //    This serializes concurrent bootstrap requests across JVM instances and
        //    across application restarts. The lock is held until this transaction
        //    commits or rolls back. (SELECT ... FOR UPDATE)
        Role adminRole = roleRepository.findByNameLocked(RoleName.ADMIN)
                .orElseThrow(() -> new IllegalStateException("ADMIN role not found. Ensure RoleSeeder has run."));

        // 4. Check if an ADMIN already exists (under the lock)
        if (adminExists()) {
            throw new IllegalStateException("An administrator account already exists. Bootstrap is permanently disabled.");
        }

        // 5. Check username uniqueness
        if (userRepository.findByUsername(username).isPresent()) {
            throw new IllegalArgumentException("Username already exists: " + username);
        }

        // 6. Check email uniqueness
        if (userRepository.findByEmail(email).isPresent()) {
            throw new IllegalArgumentException("Email already exists: " + email);
        }

        // 7. Create user with ADMIN role only
        User user = new User();
        user.setUsername(username);
        user.setEmail(email);
        user.setPasswordHash(passwordEncoder.encode(password));
        user.setFullName(fullName != null && !fullName.isBlank() ? fullName : "System Administrator");
        user.setIsActive(true);
        user.setRoles(Set.of(adminRole));

        return userRepository.save(user);
    }

    /**
     * Constant-time string comparison to prevent timing attacks.
     */
    private boolean constantTimeEquals(String a, String b) {
        if (a == null || b == null) {
            return false;
        }
        return MessageDigest.isEqual(
                a.getBytes(StandardCharsets.UTF_8),
                b.getBytes(StandardCharsets.UTF_8));
    }
}