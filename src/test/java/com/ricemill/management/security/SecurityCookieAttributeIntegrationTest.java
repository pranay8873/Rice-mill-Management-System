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
import org.springframework.test.web.servlet.MvcResult;

import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class SecurityCookieAttributeIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private UserService userService;

    @Autowired
    private UserRepository userRepository;

    @BeforeEach
    void seed() {
        if (userRepository.findByUsername("cookie_test_user").isEmpty()) {
            userService.createUser("cookie_test_user", "cookie@rm.local", "Cookie@123", "CookieUser",
                    Set.of(RoleName.OPERATOR));
        }
    }

    @Test
    void loginCookieHasHttpOnly() throws Exception {
        MvcResult result = mockMvc.perform(post("/api/v1/auth/login")
                        .param("username", "cookie_test_user")
                        .param("password", "Cookie@123"))
                .andExpect(status().isOk())
                .andReturn();

        String cookieHeader = findRefreshCookie(result);
        assertNotNull(cookieHeader, "refreshToken Set-Cookie header must be present");
        assertTrue(cookieHeader.contains("HttpOnly"), "cookie must have HttpOnly attribute");
    }

    @Test
    void loginCookieHasSameSiteStrict() throws Exception {
        MvcResult result = mockMvc.perform(post("/api/v1/auth/login")
                        .param("username", "cookie_test_user")
                        .param("password", "Cookie@123"))
                .andExpect(status().isOk())
                .andReturn();

        String cookieHeader = findRefreshCookie(result);
        assertNotNull(cookieHeader);
        assertTrue(cookieHeader.contains("SameSite=Strict"), "cookie must have SameSite=Strict");
    }

    @Test
    void loginCookieHasCorrectPath() throws Exception {
        MvcResult result = mockMvc.perform(post("/api/v1/auth/login")
                        .param("username", "cookie_test_user")
                        .param("password", "Cookie@123"))
                .andExpect(status().isOk())
                .andReturn();

        String cookieHeader = findRefreshCookie(result);
        assertNotNull(cookieHeader);
        assertTrue(cookieHeader.contains("Path=/api/v1/auth"), "cookie must have Path=/api/v1/auth");
    }

    @Test
    void refreshCookieHasHttpOnlyAndSameSiteAndPath() throws Exception {
        // Login first
        MvcResult loginResult = mockMvc.perform(post("/api/v1/auth/login")
                        .param("username", "cookie_test_user")
                        .param("password", "Cookie@123"))
                .andExpect(status().isOk())
                .andReturn();
        String refresh = extractCookieValue(loginResult, "refreshToken");
        assertNotNull(refresh);

        // Refresh with CSRF token (Spring Security test support)
        MvcResult refreshResult = mockMvc.perform(post("/api/v1/auth/refresh")
                        .cookie(new jakarta.servlet.http.Cookie("refreshToken", refresh))
                        .with(csrf()))
                .andExpect(status().isOk())
                .andReturn();

        String cookieHeader = findRefreshCookie(refreshResult);
        assertNotNull(cookieHeader, "refresh response must set a new refreshToken cookie");
        assertTrue(cookieHeader.contains("HttpOnly"), "refresh cookie must have HttpOnly");
        assertTrue(cookieHeader.contains("SameSite=Strict"), "refresh cookie must have SameSite=Strict");
        assertTrue(cookieHeader.contains("Path=/api/v1/auth"), "refresh cookie must have Path=/api/v1/auth");
    }

    @Test
    void logoutCookieClearsPath() throws Exception {
        MvcResult loginResult = mockMvc.perform(post("/api/v1/auth/login")
                        .param("username", "cookie_test_user")
                        .param("password", "Cookie@123"))
                .andExpect(status().isOk())
                .andReturn();
        String refresh = extractCookieValue(loginResult, "refreshToken");
        assertNotNull(refresh);

        MvcResult logoutResult = mockMvc.perform(post("/api/v1/auth/logout")
                        .cookie(new jakarta.servlet.http.Cookie("refreshToken", refresh))
                        .with(csrf()))
                .andExpect(status().isOk())
                .andReturn();

        String cookieHeader = findRefreshCookie(logoutResult);
        assertNotNull(cookieHeader, "logout must set a clearing cookie");
        assertTrue(cookieHeader.contains("Path=/api/v1/auth"), "clearing cookie must have Path=/api/v1/auth");
        assertTrue(cookieHeader.contains("Max-Age=0"), "clearing cookie must have Max-Age=0");
    }

    private String findRefreshCookie(MvcResult result) {
        for (String h : result.getResponse().getHeaders("Set-Cookie")) {
            if (h.startsWith("refreshToken=")) {
                return h;
            }
        }
        return null;
    }

    private String extractCookieValue(MvcResult result, String name) {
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
}
