package com.ricemill.management.security;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.ricemill.management.security.entity.User;
import com.ricemill.management.security.enums.RoleName;
import com.ricemill.management.security.repository.UserRepository;
import com.ricemill.management.security.service.JwtTokenProvider;
import com.ricemill.management.security.service.UserService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.transaction.annotation.Transactional;

import java.util.Set;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
class SecurityAuthenticationIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private UserService userService;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private JwtTokenProvider jwtTokenProvider;

    @BeforeEach
    void seedUsers() {
        if (userRepository.findByUsername("admin").isEmpty()) {
            userService.createUser("admin", "admin@ricemill.local", "Admin@123", "Admin",
                    Set.of(RoleName.ADMIN));
        }
        if (userRepository.findByUsername("operator1").isEmpty()) {
            userService.createUser("operator1", "op@ricemill.local", "Op@123", "Operator",
                    Set.of(RoleName.OPERATOR));
        }
    }

    private String loginAndGetToken(String username, String password) throws Exception {
        MvcResult result = mockMvc.perform(post("/api/v1/auth/login")
                        .param("username", username)
                        .param("password", password))
                .andExpect(status().isOk())
                .andReturn();
        JsonNode node = objectMapper.readTree(result.getResponse().getContentAsString());
        return node.path("data").asText();
    }

    private String extractCookie(MvcResult result, String name) {
        for (String h : result.getResponse().getHeaders("Set-Cookie")) {
            if (h.startsWith(name + "=")) {
                String v = h.substring(name.length() + 1);
                int semi = v.indexOf(';');
                if (semi >= 0) v = v.substring(0, semi);
                return v;
            }
        }
        return null;
    }

    @Test
    void loginSuccessReturnsAccessTokenAndCookie() throws Exception {
        MvcResult result = mockMvc.perform(post("/api/v1/auth/login")
                        .param("username", "admin")
                        .param("password", "Admin@123"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value(200))
                .andReturn();
        String token = extractCookie(result, "refreshToken");
        org.junit.jupiter.api.Assertions.assertNotNull(token);
    }

    @Test
    void loginInvalidCredentialsReturns401() throws Exception {
        mockMvc.perform(post("/api/v1/auth/login")
                        .param("username", "admin")
                        .param("password", "wrong"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void loginInactiveUserRejected() throws Exception {
        userService.createUser("inactive1", "inactive@ricemill.local", "Pass@123", "Inactive",
                Set.of(RoleName.OPERATOR));
        User u = userRepository.findByUsername("inactive1").orElseThrow();
        u.setIsActive(false);
        userRepository.save(u);

        mockMvc.perform(post("/api/v1/auth/login")
                        .param("username", "inactive1")
                        .param("password", "Pass@123"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void validAccessTokenAccessesProtectedEndpoint() throws Exception {
        String token = loginAndGetToken("admin", "Admin@123");
        mockMvc.perform(get("/api/v1/auth/me")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.username").value("admin"))
                .andExpect(jsonPath("$.data.passwordHash").doesNotExist());
    }

    @Test
    void invalidSignatureRejected() throws Exception {
        String token = loginAndGetToken("admin", "Admin@123");
        String tampered = token.substring(0, token.length() - 5) + "XXXXX";
        mockMvc.perform(get("/api/v1/auth/me")
                        .header("Authorization", "Bearer " + tampered))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void expiredTokenRejected() throws Exception {
        // Generate a valid JWT signed with the test secret whose expiration is in the past
        String secret = "test-secret-key-at-least-256-bits-long-for-hs256-algorithm-padding";
        javax.crypto.SecretKey key = io.jsonwebtoken.security.Keys.hmacShaKeyFor(secret.getBytes(java.nio.charset.StandardCharsets.UTF_8));
        String expiredToken = io.jsonwebtoken.Jwts.builder()
                .subject("admin")
                .claim("id", 1L)
                .claim("roles", java.util.List.of("ADMIN"))
                .claim("tokenType", "access")
                .claim("tv", 0L)
                .issuedAt(java.util.Date.from(java.time.Instant.now().minusSeconds(120)))
                .expiration(java.util.Date.from(java.time.Instant.now().minusSeconds(60)))
                .signWith(key)
                .compact();

        // Verify signature is valid but token is expired
        org.junit.jupiter.api.Assertions.assertTrue(jwtTokenProvider.validateToken(expiredToken) == false);

        mockMvc.perform(get("/api/v1/auth/me")
                        .header("Authorization", "Bearer " + expiredToken))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void malformedTokenRejected() throws Exception {
        mockMvc.perform(get("/api/v1/auth/me")
                        .header("Authorization", "Bearer not.a.valid.jwt"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void refreshTokenAsAccessTokenRejected() throws Exception {
        MvcResult loginResult = mockMvc.perform(post("/api/v1/auth/login")
                        .param("username", "admin")
                        .param("password", "Admin@123"))
                .andExpect(status().isOk())
                .andReturn();
        String refresh = extractCookie(loginResult, "refreshToken");
        mockMvc.perform(get("/api/v1/auth/me")
                        .header("Authorization", "Bearer " + refresh))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void accessTokenAsRefreshRejected() throws Exception {
        String token = loginAndGetToken("admin", "Admin@123");
        mockMvc.perform(post("/api/v1/auth/refresh")
                        .cookie(new jakarta.servlet.http.Cookie("refreshToken", token))
                        .with(csrf()))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void refreshRotationWorks() throws Exception {
        MvcResult loginResult = mockMvc.perform(post("/api/v1/auth/login")
                        .param("username", "admin")
                        .param("password", "Admin@123"))
                .andExpect(status().isOk())
                .andReturn();
        String oldRefresh = extractCookie(loginResult, "refreshToken");

        MvcResult refreshResult = mockMvc.perform(post("/api/v1/auth/refresh")
                        .cookie(new jakarta.servlet.http.Cookie("refreshToken", oldRefresh))
                        .with(csrf()))
                .andExpect(status().isOk())
                .andReturn();
        String newRefresh = extractCookie(refreshResult, "refreshToken");
        org.junit.jupiter.api.Assertions.assertNotNull(newRefresh);
        org.junit.jupiter.api.Assertions.assertNotEquals(oldRefresh, newRefresh);
    }

    @Test
    void reuseOfOldRefreshTokenRejected() throws Exception {
        MvcResult loginResult = mockMvc.perform(post("/api/v1/auth/login")
                        .param("username", "admin")
                        .param("password", "Admin@123"))
                .andExpect(status().isOk())
                .andReturn();
        String oldRefresh = extractCookie(loginResult, "refreshToken");

        mockMvc.perform(post("/api/v1/auth/refresh")
                        .cookie(new jakarta.servlet.http.Cookie("refreshToken", oldRefresh))
                        .with(csrf()))
                .andExpect(status().isOk());

        mockMvc.perform(post("/api/v1/auth/refresh")
                        .cookie(new jakarta.servlet.http.Cookie("refreshToken", oldRefresh))
                        .with(csrf()))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void logoutRevokesToken() throws Exception {
        MvcResult loginResult = mockMvc.perform(post("/api/v1/auth/login")
                        .param("username", "admin")
                        .param("password", "Admin@123"))
                .andExpect(status().isOk())
                .andReturn();
        String refresh = extractCookie(loginResult, "refreshToken");

        mockMvc.perform(post("/api/v1/auth/logout")
                        .cookie(new jakarta.servlet.http.Cookie("refreshToken", refresh))
                        .with(csrf()))
                .andExpect(status().isOk());

        mockMvc.perform(post("/api/v1/auth/refresh")
                        .cookie(new jakarta.servlet.http.Cookie("refreshToken", refresh))
                        .with(csrf()))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void passwordChangeInvalidatesRefreshTokens() throws Exception {
        MvcResult loginResult = mockMvc.perform(post("/api/v1/auth/login")
                        .param("username", "admin")
                        .param("password", "Admin@123"))
                .andExpect(status().isOk())
                .andReturn();
        String refresh = extractCookie(loginResult, "refreshToken");
        String access = loginAndGetToken("admin", "Admin@123");

        mockMvc.perform(post("/api/v1/auth/change-password")
                        .header("Authorization", "Bearer " + access)
                        .param("currentPassword", "Admin@123")
                        .param("newPassword", "NewAdmin@123"))
                .andExpect(status().isOk());

        mockMvc.perform(post("/api/v1/auth/refresh")
                        .cookie(new jakarta.servlet.http.Cookie("refreshToken", refresh))
                        .with(csrf()))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void deactivatedUserAccessTokenRejected() throws Exception {
        String token = loginAndGetToken("operator1", "Op@123");
        User u = userRepository.findByUsername("operator1").orElseThrow();
        u.setIsActive(false);
        userRepository.save(u);

        mockMvc.perform(get("/api/v1/auth/me")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void unauthenticatedAccessToProtectedEndpointReturns401() throws Exception {
        mockMvc.perform(get("/api/v1/auth/me"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void loginRateLimitingBlocksAfterRepeatedFailures() throws Exception {
        String username = "ratelimituser";
        // Create user
        userService.createUser(username, "rl@rm.local", "Pass@123", "RL", java.util.Set.of(com.ricemill.management.security.enums.RoleName.OPERATOR));

        // 5 failed attempts
        for (int i = 0; i < 5; i++) {
            mockMvc.perform(post("/api/v1/auth/login")
                            .param("username", username)
                            .param("password", "wrong"))
                    .andExpect(status().isUnauthorized());
        }
        // 6th attempt should be blocked (429)
        mockMvc.perform(post("/api/v1/auth/login")
                        .param("username", username)
                        .param("password", "Pass@123"))
                .andExpect(status().isTooManyRequests());
    }
}
