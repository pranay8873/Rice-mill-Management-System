package com.ricemill.management.security;

import com.ricemill.management.security.entity.User;
import com.ricemill.management.security.repository.UserRepository;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.junit.jupiter.EnabledIf;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.support.TransactionTemplate;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * MySQL-specific concurrency test for the first-time ADMIN bootstrap endpoint.
 *
 * <p>Gated by {@code -Dmysql.test=true} so it only runs when explicitly enabled.
 * By default (no flag) this test is skipped and the suite stays green on H2.
 *
 * <p>To run against a real, isolated MySQL test database (never the dev DB):
 * <pre>
 *   export DB_URL='jdbc:mysql://localhost:3306/ricemill_test?useSSL=false&amp;allowPublicKeyRetrieval=true&amp;serverTimezone=UTC'
 *   export DB_USERNAME='root'
 *   export DB_PASSWORD='root'
 *   ./mvnw test -Dmysql.test=true \
 *     -Dtest=ConcurrentBootstrapIntegrationTest \
 *     -Dspring.datasource.url="$DB_URL" \
 *     -Dspring.datasource.username="$DB_USERNAME" \
 *     -Dspring.datasource.password="$DB_PASSWORD" \
 *     -Dspring.datasource.driver-class-name=com.mysql.cj.jdbc.Driver \
 *     -Dspring.jpa.hibernate.ddl-auto=create-drop
 * </pre>
 * Prerequisites: MySQL 8 running locally; create database {@code ricemill_test} first.
 * Note: H2 does not enforce SERIALIZABLE the way InnoDB does, so this test is
 * expected to fail when run against H2; it must be run against MySQL to verify
 * requirement 4 (SERIALIZABLE reliability).
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("mysql-test")
@TestPropertySource(properties = "app.security.admin-setup-key=test-setup-key-12345")
@EnabledIf("#{systemProperties['mysql.test'] == 'true'}")
class ConcurrentBootstrapIntegrationTest {

    private static final String SETUP_KEY = "test-setup-key-12345";
    private static final int CONCURRENCY = 5;

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private TransactionTemplate transactionTemplate;

    @AfterEach
    void cleanup() {
        transactionTemplate.execute(status -> {
            for (int i = 0; i < CONCURRENCY; i++) {
                User u = userRepository.findByUsername("concbootstrap" + i).orElse(null);
                if (u != null) {
                    userRepository.delete(u);
                }
            }
            return null;
        });
    }

    @Test
    void concurrentBootstrapCreatesExactlyOneAdmin() throws Exception {
        CountDownLatch startLatch = new CountDownLatch(1);
        ExecutorService executor = Executors.newFixedThreadPool(CONCURRENCY);
        List<Future<Integer>> futures = new ArrayList<>();

        for (int i = 0; i < CONCURRENCY; i++) {
            final int idx = i;
            futures.add(executor.submit(() -> {
                startLatch.await();
                String body = "{"
                        + "\"setupKey\":\"" + SETUP_KEY + "\","
                        + "\"username\":\"concbootstrap" + idx + "\","
                        + "\"password\":\"StrongPass@123\","
                        + "\"email\":\"concbootstrap" + idx + "@rm.local\","
                        + "\"fullName\":\"Concurrent Bootstrap " + idx + "\""
                        + "}";
                var result = mockMvc.perform(post("/api/v1/auth/bootstrap-admin")
                                .contentType(org.springframework.http.MediaType.APPLICATION_JSON)
                                .content(body))
                        .andReturn();
                return result.getResponse().getStatus();
            }));
        }

        startLatch.countDown();

        int successes = 0;
        int conflicts = 0;
        for (Future<Integer> f : futures) {
            int s = f.get(60, TimeUnit.SECONDS);
            if (s == 201) successes++;
            else if (s == 409) conflicts++;
            else fail("Unexpected status from concurrent bootstrap: " + s);
        }
        executor.shutdown();

        assertEquals(1, successes, "Exactly one bootstrap request must succeed");
        assertEquals(CONCURRENCY - 1, conflicts, "All remaining requests must receive 409 Conflict");

        long adminCount = 0;
        long totalRows = 0;
        for (int i = 0; i < CONCURRENCY; i++) {
            User u = userRepository.findByUsername("concbootstrap" + i).orElse(null);
            if (u != null) {
                totalRows++;
                if (u.getRoles().stream().anyMatch(r -> r.getName() == com.ricemill.management.security.enums.RoleName.ADMIN)) {
                    adminCount++;
                }
            }
        }
        assertEquals(1, adminCount, "Exactly one ADMIN account must exist after concurrent bootstrap");
        assertEquals(1, totalRows, "Only the single successful admin row must remain; no partial records");
    }
}