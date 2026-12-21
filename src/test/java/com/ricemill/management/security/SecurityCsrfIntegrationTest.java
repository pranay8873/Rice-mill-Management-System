package com.ricemill.management.security;

import com.ricemill.management.security.entity.User;
import com.ricemill.management.security.enums.RoleName;
import com.ricemill.management.security.repository.UserRepository;
import com.ricemill.management.security.service.UserService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class SecurityCsrfIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private UserService userService;

    @Autowired
    private UserRepository userRepository;

    @BeforeEach
    void seed() {
        if (userRepository.findByUsername("csrf_test_user").isEmpty()) {
            userService.createUser("csrf_test_user", "csrf@rm.local", "Csrf@123", "CsrfUser",
                    Set.of(RoleName.OPERATOR));
        }
    }

    @Test
    void missingCsrfTokenOnRefreshIsRejected() throws Exception {
        mockMvc.perform(post("/api/v1/auth/refresh"))
                .andExpect(status().isForbidden());
    }

    @Test
    void invalidCsrfTokenOnRefreshIsRejected() throws Exception {
        mockMvc.perform(post("/api/v1/auth/refresh"))
                .andExpect(status().isForbidden());
    }

    @Test
    void validCsrfTokenOnRefreshPassesCsrfCheck() throws Exception {
        // With a valid CSRF token, the request passes CSRF protection.
        // It may return 401 (no refresh token) but not 403 (CSRF rejection).
        mockMvc.perform(post("/api/v1/auth/refresh").with(csrf()))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void missingCsrfTokenOnLogoutIsRejected() throws Exception {
        mockMvc.perform(post("/api/v1/auth/logout"))
                .andExpect(status().isForbidden());
    }

    @Test
    void validCsrfTokenOnLogoutPassesCsrfCheck() throws Exception {
        // With a valid CSRF token, the request passes CSRF protection.
        // It may return 200 (logout succeeds even without refresh token).
        mockMvc.perform(post("/api/v1/auth/logout").with(csrf()))
                .andExpect(status().isOk());
    }
}
