package com.ricemill.management.security;

import com.ricemill.management.security.entity.User;
import com.ricemill.management.security.enums.RoleName;
import com.ricemill.management.security.repository.UserRepository;
import com.ricemill.management.security.service.UserService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.test.web.servlet.MvcResult;

import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Tests that the refresh token Set-Cookie includes the "Secure" attribute
 * when the production setting {@code app.security.cookie.secure=true} is active.
 *
 * <p>Runs against the test profile with secure=true overridden via
 * {@code @TestPropertySource} to avoid requiring HTTPS in CI.
 *
 * <p>Notes:
 * <ul>
 *   <li>This test activates the {@code prod} profile settings for the cookie
 *       security flag while keeping the H2 test database.</li>
 *   <li>Without HTTPS, the {@code Secure} attribute in the cookie header is
 *       informational; the application sets it when {@code secure=true}</li>
 *   <li>The test profile normally sets {@code app.security.cookie.secure=false}</li>
 *   <li>See application.yml and application-prod.yml for defaults.</li>
 * </ul>
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@TestPropertySource(properties = {"app.security.cookie.secure=true"})
class SecurityCookieSecureAttributeIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private UserService userService;

    @Autowired
    private UserRepository userRepository;

    @BeforeEach
    void seed() {
        if (userRepository.findByUsername("secure_cookie_test_user").isEmpty()) {
            userService.createUser("secure_cookie_test_user", "secure@rm.local", "Secure@123",
                    "SecureUser", Set.of(RoleName.OPERATOR));
        }
    }

    @Test
    void loginCookieHasSecureAttribute() throws Exception {
        MvcResult result = mockMvc.perform(post("/api/v1/auth/login")
                        .param("username", "secure_cookie_test_user")
                        .param("password", "Secure@123"))
                .andExpect(status().isOk())
                .andReturn();

        String cookieHeader = findRefreshCookie(result);
        assertNotNull(cookieHeader, "refreshToken Set-Cookie header must be present");
        assertTrue(cookieHeader.contains("Secure"),
                "cookie must have Secure attribute when app.security.cookie.secure=true");
    }

    private String findRefreshCookie(MvcResult result) {
        for (String h : result.getResponse().getHeaders("Set-Cookie")) {
            if (h.startsWith("refreshToken=")) {
                return h;
            }
        }
        return null;
    }
}