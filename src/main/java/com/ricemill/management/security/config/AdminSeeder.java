package com.ricemill.management.security.config;

import org.springframework.boot.CommandLineRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Automatic ADMIN creation is intentionally disabled.
 *
 * <p>The first administrator must be created explicitly via the
 * {@code POST /api/v1/auth/bootstrap-admin} endpoint using a one-time
 * developer-provided setup key. This avoids committing or hardcoding
 * default credentials.
 */
@Configuration
public class AdminSeeder {

    /**
     * No-op runner. Automatic ADMIN seeding is disabled.
     */
    @Bean
    public CommandLineRunner seedAdmin() {
        return args -> {
            // No automatic admin creation. Bootstrap endpoint handles first-time setup.
        };
    }
}