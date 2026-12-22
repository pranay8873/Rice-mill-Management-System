package com.ricemill.management.security;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.ricemill.management.security.entity.RefreshToken;
import com.ricemill.management.security.entity.User;
import com.ricemill.management.security.repository.RefreshTokenRepository;
import com.ricemill.management.security.repository.UserRepository;
import com.ricemill.management.security.service.UserService;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Lazy;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.junit.jupiter.EnabledIf;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.transaction.annotation.Transactional;

import java.util.Set;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("mysql-test")
@EnabledIf("#{systemProperties['mysql.test'] == 'true'}")
public class ConcurrentRefreshIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private UserService userService;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private RefreshTokenRepository refreshTokenRepository;

    @Autowired
    private org.springframework.transaction.support.TransactionTemplate transactionTemplate;

    @BeforeEach
    void seedUsers() {
        if (userRepository.findByUsername("concurrent_test_user").isEmpty()) {
            userService.createUser("concurrent_test_user", "concurrent_test@ricemill.local", "ConcurrentTest@123", "Admin",
                    Set.of(com.ricemill.management.security.enums.RoleName.ADMIN));
        }
    }

    private String extractRefreshToken(MvcResult result) {
        for (String h : result.getResponse().getHeaders("Set-Cookie")) {
            if (h.startsWith("refreshToken=")) {
                String v = h.substring("refreshToken=".length());
                int semi = v.indexOf(';');
                if (semi >= 0) v = v.substring(0, semi);
                return v;
            }
        }
        return null;
    }

    private String hashToken(String token) {
        try {
            java.security.MessageDigest digest = java.security.MessageDigest.getInstance("SHA-256");
            byte[] hash = digest.digest(token.getBytes(java.nio.charset.StandardCharsets.UTF_8));
            return java.util.Base64.getEncoder().encodeToString(hash);
        } catch (Exception e) {
            throw new RuntimeException(e);
        }
    }

    @Test
    void concurrentRefreshSameToken() throws Exception {
        // 1. Login to obtain a refresh token.
        MvcResult loginResult = mockMvc.perform(post("/api/v1/auth/login")
                        .param("username", "concurrent_test_user")
                        .param("password", "ConcurrentTest@123"))
                .andExpect(status().isOk())
                .andReturn();
        String originalRefresh = extractRefreshToken(loginResult);
        assertNotNull(originalRefresh);

        // Track tokens for cleanup.
        java.util.List<String> createdTokens = java.util.Collections.singletonList(originalRefresh);

        try {
            // 2. Fire two concurrent refresh requests using the same token.
            CountDownLatch startLatch = new CountDownLatch(1);
            ExecutorService executor = Executors.newFixedThreadPool(2);

            Future<Integer> future1 = executor.submit(() -> {
                startLatch.await();
                MvcResult result = mockMvc.perform(post("/api/v1/auth/refresh")
                                .cookie(new jakarta.servlet.http.Cookie("refreshToken", originalRefresh))
                                .with(csrf()))
                        .andReturn();
                return result.getResponse().getStatus();
            });

            Future<Integer> future2 = executor.submit(() -> {
                startLatch.await();
                MvcResult result = mockMvc.perform(post("/api/v1/auth/refresh")
                                .cookie(new jakarta.servlet.http.Cookie("refreshToken", originalRefresh))
                                .with(csrf()))
                        .andReturn();
                return result.getResponse().getStatus();
            });

            // Start both requests simultaneously.
            startLatch.countDown();

            int status1 = future1.get(30, TimeUnit.SECONDS);
            int status2 = future2.get(30, TimeUnit.SECONDS);
            executor.shutdown();

            // 3. At most one request succeeds (200), the other is rejected (401).
            boolean oneSucceeded = (status1 == 200 && status2 == 401) || (status1 == 401 && status2 == 200);
            boolean bothRejected = (status1 == 401 && status2 == 401);
            assertTrue(oneSucceeded || bothRejected,
                    "Expected at most one success (200) and the other rejected (401), but got: " + status1 + " and " + status2);

            // 4. Verify database consistency: the original token must be revoked.
            String originalHash = hashToken(originalRefresh);
            RefreshToken originalToken = refreshTokenRepository.findByTokenHashForRead(originalHash).orElse(null);
            assertNotNull(originalToken, "original token must exist in DB");
            assertTrue(originalToken.getRevoked(), "original token must be revoked after concurrent refresh");

            // 5. No duplicate replacement tokens: at most one non-revoked replacement token
            // may exist for this user (the one issued by the successful request, if any).
            User admin = userRepository.findByUsername("concurrent_test_user").orElseThrow();
            long activeCount = refreshTokenRepository.findByUserAndRevokedFalseAndExpiryDateAfter(admin, java.time.LocalDateTime.now()).size();
            assertTrue(activeCount <= 1, "expected at most one active replacement token, but found: " + activeCount);

        } finally {
            // Cleanup: delete all refresh tokens and the test user.
            transactionTemplate.execute(status -> {
                User testUser = userRepository.findByUsername("concurrent_test_user").orElse(null);
                if (testUser != null) {
                    refreshTokenRepository.deleteByUserId(testUser.getId());
                    userRepository.delete(testUser);
                }
                return null;
            });
        }
    }
}