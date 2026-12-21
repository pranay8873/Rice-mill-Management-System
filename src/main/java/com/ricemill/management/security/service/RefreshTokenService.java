package com.ricemill.management.security.service;

import com.ricemill.management.security.entity.RefreshToken;
import com.ricemill.management.security.entity.User;
import com.ricemill.management.security.repository.RefreshTokenRepository;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.time.LocalDateTime;
import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.security.MessageDigest;
import java.util.Base64;
import java.util.Optional;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;

@Service
public class RefreshTokenService {

    private final RefreshTokenRepository refreshTokenRepository;
    private final JwtTokenProvider jwtTokenProvider;
    private final RefreshTokenRevocationService refreshTokenRevocationService;
    private final boolean secureCookie;

    public RefreshTokenService(RefreshTokenRepository refreshTokenRepository, JwtTokenProvider jwtTokenProvider,
            RefreshTokenRevocationService refreshTokenRevocationService,
            @org.springframework.beans.factory.annotation.Value("${app.security.cookie.secure:true}") boolean secureCookie) {
        this.refreshTokenRepository = refreshTokenRepository;
        this.jwtTokenProvider = jwtTokenProvider;
        this.refreshTokenRevocationService = refreshTokenRevocationService;
        this.secureCookie = secureCookie;
    }

    @Transactional
    public void createRefreshToken(User user, jakarta.servlet.http.HttpServletResponse response) {
        // Generate a random token string
        String rawToken = generateRawToken();

        // Hash the token before storing
        String tokenHash = hashToken(rawToken);

        // Set expiry (7 days from now)
        LocalDateTime expiry = LocalDateTime.now().plusDays(7);

        RefreshToken token = new RefreshToken();
        token.setTokenHash(tokenHash);
        token.setUser(user);
        token.setExpiryDate(expiry);
        token.setCreatedAt(LocalDateTime.now());
        token.setRevoked(false);

        token = refreshTokenRepository.save(token);

        // Set the cookie: HttpOnly, Secure (configurable), SameSite=Strict
        StringBuilder cookie = new StringBuilder();
        cookie.append("refreshToken=").append(rawToken);
        cookie.append("; Path=/api/v1/auth");
        cookie.append("; HttpOnly");
        if (secureCookie) {
            cookie.append("; Secure");
        }
        cookie.append("; SameSite=Strict");
        cookie.append("; Max-Age=").append(7 * 24 * 60 * 60);
        response.setHeader("Set-Cookie", cookie.toString());
    }

    @Transactional
    public void rotateRefreshToken(String refreshToken, jakarta.servlet.http.HttpServletResponse response) {
        // Decode and hash the incoming token to find it
        String tokenHash = hashToken(refreshToken);

        RefreshToken existing = refreshTokenRepository.findByTokenHash(tokenHash)
                .orElseThrow(() -> new UsernameNotFoundException("Refresh token not found"));

        if (existing.getRevoked() || existing.getExpiryDate().isBefore(LocalDateTime.now())) {
            // Token reused/invalid. Do NOT call revokeAllForUserById here because
            // we hold a pessimistic lock on this row and the REQUIRES_NEW update
            // would deadlock. Instead, throw and let the controller handle revocation.
            throw new UsernameNotFoundException("Refresh token revoked or expired");
        }

        // Revoke the old token, record rotation info
        existing.setRevoked(true);
        existing.setRotatedAt(LocalDateTime.now());
        refreshTokenRepository.save(existing);

        // Create new refresh token for the same user
        createRefreshToken(existing.getUser(), response);
    }

    @Transactional
    public void revokeRefreshToken(String refreshToken) {
        String tokenHash = hashToken(refreshToken);
        RefreshToken existing = refreshTokenRepository.findByTokenHash(tokenHash)
                .orElse(null);
        if (existing != null) {
            existing.setRevoked(true);
            refreshTokenRepository.save(existing);
        }
    }

    @Transactional
    public void clearRefreshTokenCookie(jakarta.servlet.http.HttpServletResponse response) {
        StringBuilder cookie = new StringBuilder();
        cookie.append("refreshToken=; Path=/api/v1/auth; HttpOnly");
        if (secureCookie) {
            cookie.append("; Secure");
        }
        cookie.append("; SameSite=Strict; Max-Age=0");
        response.setHeader("Set-Cookie", cookie.toString());
    }

    @Transactional(readOnly = true)
    public String getUsernameFromRefreshToken(String refreshToken) {
        String tokenHash = hashToken(refreshToken);
        RefreshToken token = refreshTokenRepository.findByTokenHashForRead(tokenHash)
                .orElse(null);
        if (token == null || token.getRevoked() || token.getExpiryDate().isBefore(LocalDateTime.now())) {
            return null;
        }
        return token.getUser().getUsername();
    }

    @Transactional(readOnly = true)
    public boolean isRevokedRefreshToken(String refreshToken) {
        String tokenHash = hashToken(refreshToken);
        RefreshToken token = refreshTokenRepository.findByTokenHashForRead(tokenHash)
                .orElse(null);
        if (token == null) return false;
        return Boolean.TRUE.equals(token.getRevoked())
                && !token.getExpiryDate().isBefore(LocalDateTime.now());
    }

    /**
     * Returns the owning user's ID if the given refresh token is a revoked (but not
     * expired) token, indicating reuse. Returns null otherwise. Uses a non-locking
     * read so that the subsequent REQUIRES_NEW revocation is not deadlocked by a
     * held pessimistic lock.
     */
    @Transactional(readOnly = true)
    public Long getUserIdFromRevokedToken(String refreshToken) {
        String tokenHash = hashToken(refreshToken);
        RefreshToken token = refreshTokenRepository.findByTokenHashForRead(tokenHash)
                .orElse(null);
        if (token == null || !Boolean.TRUE.equals(token.getRevoked())) {
            return null;
        }
        if (token.getExpiryDate().isBefore(LocalDateTime.now())) {
            return null;
        }
        return token.getUser().getId();
    }

    @Transactional(readOnly = true)
    public boolean isRevoked(String refreshToken) {
        String tokenHash = hashToken(refreshToken);
        RefreshToken token = refreshTokenRepository.findByTokenHashForRead(tokenHash)
                .orElse(null);
        if (token == null) return true;
        return token.getRevoked() || token.getExpiryDate().isBefore(LocalDateTime.now());
    }

    @Transactional(readOnly = true)
    public boolean isValid(String refreshToken) {
        String tokenHash = hashToken(refreshToken);
        RefreshToken token = refreshTokenRepository.findByTokenHashForRead(tokenHash)
                .orElse(null);
        if (token == null) return false;
        return !token.getRevoked() && !token.getExpiryDate().isBefore(LocalDateTime.now());
    }

    private String hashToken(String token) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            byte[] hash = digest.digest(token.getBytes(StandardCharsets.UTF_8));
            return java.util.Base64.getEncoder().encodeToString(hash);
        } catch (Exception e) {
            throw new RuntimeException("Failed to hash token", e);
        }
    }

    private String generateRawToken() {
        return java.util.UUID.randomUUID().toString() + "-" + java.util.UUID.randomUUID().toString();
    }
}