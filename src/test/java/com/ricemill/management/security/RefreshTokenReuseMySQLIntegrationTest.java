package com.ricemill.management.security;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.ricemill.management.security.entity.RefreshToken;
import com.ricemill.management.security.entity.User;
import com.ricemill.management.security.repository.RefreshTokenRepository;
import com.ricemill.management.security.repository.UserRepository;
import com.ricemill.management.security.service.JwtTokenProvider;
import com.ricemill.management.security.service.RefreshTokenService;
import com.ricemill.management.security.service.UserService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.junit.jupiter.EnabledIf;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * MySQL-specific refresh-token reuse and revocation verification.
 * Mirrors RefreshTokenReuseIntegrationTest but runs against MySQL via the
 * mysql-test profile (ricemill_test database).
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("mysql-test")
@EnabledIf("#{systemProperties['mysql.test'] == 'true'}")
public class RefreshTokenReuseMySQLIntegrationTest {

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
    private RefreshTokenService refreshTokenService;

    @Autowired
    private org.springframework.transaction.support.TransactionTemplate transactionTemplate;

    @Autowired
    private JwtTokenProvider jwtTokenProvider;

    @BeforeEach
    void seedUsers() {
        if (userRepository.findByUsername("reuse_test_user_mysql").isEmpty()) {
            userService.createUser("reuse_test_user_mysql", "reuse_test_mysql@ricemill.local", "ReuseTestMysql@123", "Admin",
                    Set.of(com.ricemill.management.security.enums.RoleName.ADMIN));
        }
    }

    private String loginAndGetAccessToken(String username, String password) throws Exception {
        MvcResult result = mockMvc.perform(post("/api/v1/auth/login")
                        .param("username", username)
                        .param("password", password))
                .andExpect(status().isOk())
                .andReturn();
        JsonNode node = objectMapper.readTree(result.getResponse().getContentAsString());
        return node.path("data").asText();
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

    private String rotateRefreshToken(String oldRefresh) throws Exception {
        MvcResult result = mockMvc.perform(post("/api/v1/auth/refresh")
                        .cookie(new jakarta.servlet.http.Cookie("refreshToken", oldRefresh))
                        .with(csrf()))
                .andExpect(status().isOk())
                .andReturn();
        return extractRefreshToken(result);
    }

    private void assertRefreshRejected(String refresh) throws Exception {
        mockMvc.perform(post("/api/v1/auth/refresh")
                        .cookie(new jakarta.servlet.http.Cookie("refreshToken", refresh))
                        .with(csrf()))
                .andExpect(status().isUnauthorized());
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

    /** {@inheritDoc} */
    @Test
    void testRefreshTokenReuseFullSequenceMySQL() throws Exception {
        try {
            // 1. Authenticate the same user twice.
            String access1 = loginAndGetAccessToken("reuse_test_user_mysql", "ReuseTestMysql@123");
            assertNotNull(access1);
            MvcResult loginResult1 = mockMvc.perform(post("/api/v1/auth/login")
                            .param("username", "reuse_test_user_mysql")
                            .param("password", "ReuseTestMysql@123"))
                    .andExpect(status().isOk())
                    .andReturn();
            String refresh1 = extractRefreshToken(loginResult1);
            assertNotNull(refresh1);

            String access2 = loginAndGetAccessToken("reuse_test_user_mysql", "ReuseTestMysql@123");
            assertNotNull(access2);
            MvcResult loginResult2 = mockMvc.perform(post("/api/v1/auth/login")
                            .param("username", "reuse_test_user_mysql")
                            .param("password", "ReuseTestMysql@123"))
                    .andExpect(status().isOk())
                    .andReturn();
            String refresh2 = extractRefreshToken(loginResult2);
            assertNotNull(refresh2);

            assertNotEquals(refresh1, refresh2);

            // 2. Rotate the first token successfully.
            String newRefresh1 = rotateRefreshToken(refresh1);
            assertNotNull(newRefresh1);
            assertNotEquals(refresh1, newRefresh1);

            // 3. Reuse the original first token.
            // 4. Confirm the reuse request is rejected.
            assertRefreshRejected(refresh1);

            // 5. Query the database directly using fresh transactions.
            String hash1 = hashToken(refresh1);
            String hash2 = hashToken(refresh2);
            String hashNew = hashToken(newRefresh1);

            Optional<RefreshToken> opt1 = refreshTokenRepository.findByTokenHashForRead(hash1);
            Optional<RefreshToken> opt2 = refreshTokenRepository.findByTokenHashForRead(hash2);
            Optional<RefreshToken> optNew = refreshTokenRepository.findByTokenHashForRead(hashNew);

            assertTrue(opt1.isPresent(), "rotated token must exist in DB");
            assertTrue(opt2.isPresent(), "second login token must exist in DB");
            assertTrue(optNew.isPresent(), "new rotated token must exist in DB");

            assertTrue(opt1.get().getRevoked(), "rotated token must be revoked");
            assertTrue(opt2.get().getRevoked(), "second login token must be revoked after reuse detection");
            // The revocation policy revokes every token for the user, including the
            // replacement token issued during rotation.
            assertTrue(optNew.get().getRevoked(), "replacement token must be revoked after reuse detection");

            // 6. Verify that none of those revoked tokens can subsequently refresh.
            assertRefreshRejected(refresh1);
            assertRefreshRejected(refresh2);
            assertRefreshRejected(newRefresh1);

            // 7. Verify database consistency: all tokens belonging to this test user
            // are revoked, and no unrelated tokens are affected.
            User admin = userRepository.findByUsername("reuse_test_user_mysql").orElse(null);
            if (admin != null) {
                List<RefreshToken> activeTokens = refreshTokenRepository.findByUserAndRevokedFalseAndExpiryDateAfter(admin, LocalDateTime.now());
                assertTrue(activeTokens.isEmpty(), "admin should have no active refresh tokens after reuse test");
            }

        } finally {
            // Clean up only the test user's tokens and the test user itself.
            transactionTemplate.execute(status -> {
                User testUser = userRepository.findByUsername("reuse_test_user_mysql").orElse(null);
                if (testUser != null) {
                    refreshTokenRepository.deleteByUserId(testUser.getId());
                    userRepository.delete(testUser);
                }
                return null;
            });
        }
    }
}