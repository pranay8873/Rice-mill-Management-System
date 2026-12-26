package com.ricemill.management.security.service;

import com.ricemill.management.farmer.entity.Farmer;
import com.ricemill.management.farmer.repository.FarmerRepository;
import com.ricemill.management.security.entity.FarmerOtp;
import com.ricemill.management.security.entity.Role;
import com.ricemill.management.security.entity.User;
import com.ricemill.management.security.enums.RoleName;
import com.ricemill.management.security.otp.OtpDeliveryNotConfiguredException;
import com.ricemill.management.security.otp.OtpDeliveryService;
import com.ricemill.management.security.repository.FarmerOtpRepository;
import com.ricemill.management.security.repository.RoleRepository;
import com.ricemill.management.security.repository.UserRepository;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.HashSet;
import java.util.HexFormat;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * Handles passwordless OTP authentication exclusively for existing, active {@link Farmer} records.
 *
 * <p>Security invariants:
 * <ul>
 *   <li>Never creates a {@code Farmer} record or a login for an unregistered mobile number.</li>
 *   <li>Stores only salted HMAC-SHA256 hashes of OTPs; never logs or returns plaintext OTPs.</li>
 *   <li>Enforces 5-minute expiry, 5 max verification attempts, 60-second resend cooldown, and
 *       rate limiting by IP and phone number.</li>
 *   <li>Issues standard JWT access tokens and HttpOnly refresh cookies using the existing auth stack.</li>
 *   <li>Returns generic messages to prevent farmer mobile-number enumeration.</li>
 * </ul>
 */
@Service
public class FarmerOtpAuthService {

    public static final int OTP_EXPIRY_MINUTES = 5;
    public static final int RESEND_COOLDOWN_SECONDS = 60;
    public static final int MAX_ATTEMPTS = 5;
    private static final String GENERIC_OTP_RESPONSE =
            "If this mobile number is registered and active, a 6-digit OTP has been sent.";
    private static final String GENERIC_VERIFY_ERROR = "Invalid or expired OTP.";

    private final SecureRandom secureRandom = new SecureRandom();
    private final FarmerRepository farmerRepository;
    private final FarmerOtpRepository farmerOtpRepository;
    private final UserRepository userRepository;
    private final RoleRepository roleRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtTokenProvider jwtTokenProvider;
    private final RefreshTokenService refreshTokenService;
    private final OtpDeliveryService otpDeliveryService;
    private final LoginRateLimiter rateLimiter;
    private final byte[] hmacKeyBytes;

    public FarmerOtpAuthService(
            FarmerRepository farmerRepository,
            FarmerOtpRepository farmerOtpRepository,
            UserRepository userRepository,
            RoleRepository roleRepository,
            PasswordEncoder passwordEncoder,
            JwtTokenProvider jwtTokenProvider,
            RefreshTokenService refreshTokenService,
            OtpDeliveryService otpDeliveryService,
            LoginRateLimiter rateLimiter,
            @Value("${app.otp.hmac-secret:${app.security.jwt.secret}}") String hmacSecret) {
        this.farmerRepository = farmerRepository;
        this.farmerOtpRepository = farmerOtpRepository;
        this.userRepository = userRepository;
        this.roleRepository = roleRepository;
        this.passwordEncoder = passwordEncoder;
        this.jwtTokenProvider = jwtTokenProvider;
        this.refreshTokenService = refreshTokenService;
        this.otpDeliveryService = otpDeliveryService;
        this.rateLimiter = rateLimiter;
        this.hmacKeyBytes = hmacSecret.getBytes(StandardCharsets.UTF_8);
    }

    @Transactional
    public Map<String, Object> requestOtp(String rawPhoneNumber, String clientIp) {
        String phone = rawPhoneNumber == null ? "" : rawPhoneNumber.trim();
        String ipKey = "farmer-otp-req-ip:" + clientIp;
        String phoneKey = "farmer-otp-req-phone:" + phone;

        if (rateLimiter.isBlocked(ipKey) || rateLimiter.isBlocked(phoneKey)) {
            int remaining = Math.max(
                    rateLimiter.getRemainingLockoutSeconds(ipKey),
                    rateLimiter.getRemainingLockoutSeconds(phoneKey)
            );
            throw new RateLimitExceededException(
                    "Too many OTP requests. Please try again in " + remaining + " seconds."
            );
        }

        // Fail honestly with 503 if SMS delivery is not configured — never fake delivery.
        if (!otpDeliveryService.isConfigured()) {
            throw new OtpDeliveryNotConfiguredException(
                    "SMS OTP delivery is not configured on this server. Contact the administrator."
            );
        }

        // Enforce 60-second resend cooldown when a recent OTP exists for this phone number.
        LocalDateTime now = LocalDateTime.now();
        farmerOtpRepository.findTopByPhoneNumberOrderByLastSentAtDesc(phone).ifPresent(latest -> {
            long elapsedSeconds = Duration.between(latest.getLastSentAt(), now).getSeconds();
            if (elapsedSeconds < RESEND_COOLDOWN_SECONDS) {
                long remaining = RESEND_COOLDOWN_SECONDS - elapsedSeconds;
                throw new RateLimitExceededException(
                        "Please wait " + remaining + " seconds before requesting another OTP."
                );
            }
        });

        rateLimiter.recordFailure(ipKey);
        rateLimiter.recordFailure(phoneKey);

        Farmer farmer = farmerRepository.findByPhoneNumber(phone).orElse(null);
        if (farmer == null || !Boolean.TRUE.equals(farmer.getActive())) {
            // Generic response avoids disclosing whether the mobile number exists or is inactive.
            return Map.of(
                    "message", GENERIC_OTP_RESPONSE,
                    "cooldownSeconds", RESEND_COOLDOWN_SECONDS,
                    "expiresInSeconds", OTP_EXPIRY_MINUTES * 60
            );
        }

        // Invalidate any previous unused OTPs for this phone number.
        farmerOtpRepository.invalidateActiveOtpsForPhone(phone, now);

        String otpCode = generateSixDigitOtp();
        String salt = generateSalt();
        String otpHash = hashOtp(otpCode, salt);

        FarmerOtp challenge = new FarmerOtp();
        challenge.setFarmer(farmer);
        challenge.setPhoneNumber(phone);
        challenge.setOtpHash(otpHash);
        challenge.setSalt(salt);
        challenge.setAttempts(0);
        challenge.setMaxAttempts(MAX_ATTEMPTS);
        challenge.setExpiresAt(now.plusMinutes(OTP_EXPIRY_MINUTES));
        challenge.setLastSentAt(now);
        farmerOtpRepository.save(challenge);

        otpDeliveryService.sendOtp(phone, otpCode, OTP_EXPIRY_MINUTES);

        return Map.of(
                "message", GENERIC_OTP_RESPONSE,
                "cooldownSeconds", RESEND_COOLDOWN_SECONDS,
                "expiresInSeconds", OTP_EXPIRY_MINUTES * 60
        );
    }

    @Transactional
    public String verifyOtp(String rawPhoneNumber, String rawOtp, String clientIp,
                            HttpServletResponse response) {
        String phone = rawPhoneNumber == null ? "" : rawPhoneNumber.trim();
        String otp = rawOtp == null ? "" : rawOtp.trim();
        String ipKey = "farmer-otp-ver-ip:" + clientIp;
        String phoneKey = "farmer-otp-ver-phone:" + phone;

        if (rateLimiter.isBlocked(ipKey) || rateLimiter.isBlocked(phoneKey)) {
            int remaining = Math.max(
                    rateLimiter.getRemainingLockoutSeconds(ipKey),
                    rateLimiter.getRemainingLockoutSeconds(phoneKey)
            );
            throw new RateLimitExceededException(
                    "Too many failed verification attempts. Try again in " + remaining + " seconds."
            );
        }

        FarmerOtp challenge = farmerOtpRepository
                .findTopByPhoneNumberAndUsedAtIsNullAndInvalidatedAtIsNullOrderByCreatedAtDesc(phone)
                .orElse(null);

        if (challenge == null) {
            rateLimiter.recordFailure(ipKey);
            rateLimiter.recordFailure(phoneKey);
            throw new InvalidOtpException(GENERIC_VERIFY_ERROR);
        }

        LocalDateTime now = LocalDateTime.now();
        if (challenge.getExpiresAt().isBefore(now)) {
            challenge.setInvalidatedAt(now);
            farmerOtpRepository.save(challenge);
            rateLimiter.recordFailure(ipKey);
            rateLimiter.recordFailure(phoneKey);
            throw new InvalidOtpException(GENERIC_VERIFY_ERROR);
        }

        if (challenge.getAttempts() >= challenge.getMaxAttempts()) {
            challenge.setInvalidatedAt(now);
            farmerOtpRepository.save(challenge);
            rateLimiter.recordFailure(ipKey);
            rateLimiter.recordFailure(phoneKey);
            throw new InvalidOtpException("Maximum verification attempts exceeded. Please request a new OTP.");
        }

        String candidateHash = hashOtp(otp, challenge.getSalt());
        boolean matches = MessageDigest.isEqual(
                candidateHash.getBytes(StandardCharsets.UTF_8),
                challenge.getOtpHash().getBytes(StandardCharsets.UTF_8)
        );

        if (!matches) {
            int updatedAttempts = challenge.getAttempts() + 1;
            challenge.setAttempts(updatedAttempts);
            if (updatedAttempts >= challenge.getMaxAttempts()) {
                challenge.setInvalidatedAt(now);
            }
            farmerOtpRepository.save(challenge);
            rateLimiter.recordFailure(ipKey);
            rateLimiter.recordFailure(phoneKey);
            throw new InvalidOtpException(GENERIC_VERIFY_ERROR);
        }

        Farmer farmer = challenge.getFarmer();
        if (farmer == null || !Boolean.TRUE.equals(farmer.getActive())) {
            challenge.setInvalidatedAt(now);
            farmerOtpRepository.save(challenge);
            throw new InvalidOtpException(GENERIC_VERIFY_ERROR);
        }

        // Single-use invalidation prevents replay attacks.
        challenge.setUsedAt(now);
        farmerOtpRepository.save(challenge);

        rateLimiter.recordSuccess(ipKey);
        rateLimiter.recordSuccess(phoneKey);

        User farmerUser = getOrCreateFarmerUser(farmer);
        String accessToken = jwtTokenProvider.generateAccessToken(farmerUser);
        refreshTokenService.createRefreshToken(farmerUser, response);
        return accessToken;
    }

    private User getOrCreateFarmerUser(Farmer farmer) {
        return userRepository.findByFarmerId(farmer.getId())
                .map(existing -> {
                    if (!Boolean.TRUE.equals(existing.getIsActive())) {
                        existing.setIsActive(true);
                    }
                    existing.setPhoneNumber(farmer.getPhoneNumber());
                    existing.setFullName(farmer.getFullName());
                    return userRepository.save(existing);
                })
                .orElseGet(() -> {
                    Role farmerRole = roleRepository.findByName(RoleName.FARMER)
                            .orElseThrow(() -> new IllegalStateException("FARMER role not found. Ensure RoleSeeder has run."));

                    String normalizedCode = farmer.getFarmerCode().toLowerCase();
                    User user = new User();
                    user.setFarmer(farmer);
                    user.setUsername("farmer_" + normalizedCode);
                    user.setEmail(normalizedCode + "@farmer.ricemill.local");
                    user.setPhoneNumber(farmer.getPhoneNumber());
                    user.setFullName(farmer.getFullName());
                    // Unusable random password because farmers authenticate exclusively via OTP.
                    user.setPasswordHash(passwordEncoder.encode(UUID.randomUUID().toString() + UUID.randomUUID()));
                    user.setIsActive(true);
                    user.setMustChangePassword(false);
                    user.setRoles(new HashSet<>(Set.of(farmerRole)));
                    return userRepository.save(user);
                });
    }

    private String generateSixDigitOtp() {
        int code = secureRandom.nextInt(1_000_000);
        return String.format("%06d", code);
    }

    private String generateSalt() {
        byte[] bytes = new byte[16];
        secureRandom.nextBytes(bytes);
        return HexFormat.of().formatHex(bytes);
    }

    private String hashOtp(String otp, String salt) {
        try {
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(new SecretKeySpec(hmacKeyBytes, "HmacSHA256"));
            byte[] digest = mac.doFinal((salt + ":" + otp).getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(digest);
        } catch (Exception ex) {
            throw new IllegalStateException("Failed to hash OTP challenge", ex);
        }
    }

    public static class InvalidOtpException extends RuntimeException {
        public InvalidOtpException(String message) {
            super(message);
        }
    }

    public static class RateLimitExceededException extends RuntimeException {
        public RateLimitExceededException(String message) {
            super(message);
        }
    }
}
