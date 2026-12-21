package com.ricemill.management.security.config;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;

import jakarta.annotation.PostConstruct;

/**
 * Fail-fast validation for the production profile.
 *
 * <p>Ensures required secrets and credentials are present and strong enough before
 * the application finishes starting. Any failure throws {@link IllegalStateException}
 * with a clear message so misconfiguration is obvious in deployment logs.
 */
@Component
@Profile("prod")
public class ProductionSecurityValidator {

    @Value("${app.security.jwt.secret:}")
    private String jwtSecret;

    @Value("${spring.datasource.username:}")
    private String dbUsername;

    @Value("${spring.datasource.password:}")
    private String dbPassword;

    @Value("${spring.datasource.url:}")
    private String dbUrl;

    @PostConstruct
    public void validate() {
        if (jwtSecret == null || jwtSecret.isBlank()) {
            throw new IllegalStateException("JWT_SECRET must be set in production (app.security.jwt.secret).");
        }
        if (jwtSecret.getBytes(java.nio.charset.StandardCharsets.UTF_8).length < 32) {
            throw new IllegalStateException("JWT_SECRET must be at least 256 bits (32 bytes) in production.");
        }
        if (dbUrl == null || dbUrl.isBlank()) {
            throw new IllegalStateException("DB_URL must be set in production.");
        }
        if (dbUsername == null || dbUsername.isBlank()) {
            throw new IllegalStateException("DB_USERNAME must be set in production.");
        }
        if (dbPassword == null || dbPassword.isBlank()) {
            throw new IllegalStateException("DB_PASSWORD must be set in production.");
        }
    }
}