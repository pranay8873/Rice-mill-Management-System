package com.ricemill.management.security.service;

import com.ricemill.management.security.entity.User;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.Date;
import java.util.List;
import java.util.stream.Collectors;

public class JwtTokenProvider {

    private final SecretKey key;
    private final long accessTokenValidityMillis;
    private final long refreshTokenValidityMillis;

    public JwtTokenProvider(
            @Value("${app.security.jwt.secret}") String secret,
            @Value("${app.security.jwt.access-token-validity-minutes:15}") int accessTokenValidityMinutes,
            @Value("${app.security.jwt.refresh-token-validity-days:7}") int refreshTokenValidityDays) {
        if (secret == null || secret.getBytes(StandardCharsets.UTF_8).length < 32) {
            throw new IllegalArgumentException("JWT secret must be at least 256 bits (32 bytes)");
        }
        this.key = Keys.hmacShaKeyFor(secret.getBytes(StandardCharsets.UTF_8));
        this.accessTokenValidityMillis = accessTokenValidityMinutes * 60L * 1000L;
        this.refreshTokenValidityMillis = refreshTokenValidityDays * 24L * 60L * 60L * 1000L;
    }

    public String generateAccessToken(User user) {
        Instant now = Instant.now();
        Instant expiry = now.plusMillis(accessTokenValidityMillis);

        List<String> roles = user.getRoles().stream()
                .map(r -> r.getName().name())
                .collect(Collectors.toList());

        return Jwts.builder()
                .subject(user.getUsername())
                .claim("id", user.getId())
                .claim("email", user.getEmail())
                .claim("roles", roles)
                .claim("tokenType", "access")
                .claim("tv", user.getTokenVersion() != null ? user.getTokenVersion() : 0L)
                .issuedAt(Date.from(now))
                .expiration(Date.from(expiry))
                .signWith(key)
                .compact();
    }

    public String generateRefreshTokenString() {
        // Refresh token is an opaque random string stored as hash in DB
        return java.util.UUID.randomUUID().toString() + "-" + java.util.UUID.randomUUID().toString();
    }

    public Claims parseClaims(String token) {
        return Jwts.parser()
                .verifyWith(key)
                .build()
                .parseSignedClaims(token)
                .getPayload();
    }

    public boolean validateToken(String token) {
        try {
            Claims claims = parseClaims(token);
            // Ensure token has not expired
            Date expiration = claims.getExpiration();
            if (expiration == null || expiration.before(new Date())) {
                return false;
            }
            return true;
        } catch (Exception e) {
            return false;
        }
    }

    public String getUsernameFromToken(String token) {
        return parseClaims(token).getSubject();
    }

    public boolean isAccessToken(String token) {
        try {
            Claims claims = parseClaims(token);
            Object tokenType = claims.get("tokenType");
            return "access".equals(tokenType);
        } catch (Exception e) {
            return false;
        }
    }

    public long getTokenVersionFromToken(String token) {
        try {
            Claims claims = parseClaims(token);
            Object val = claims.get("tv");
            if (val == null) return -1L;
            return Long.parseLong(val.toString());
        } catch (Exception e) {
            return -1L;
        }
    }

    public Instant getAccessTokenExpiry() {
        return Instant.now().plusMillis(accessTokenValidityMillis);
    }

    public Instant getRefreshTokenExpiry() {
        return Instant.now().plusMillis(refreshTokenValidityMillis);
    }

    public long getAccessTokenValidityMillis() {
        return accessTokenValidityMillis;
    }

    public long getRefreshTokenValidityMillis() {
        return refreshTokenValidityMillis;
    }
}