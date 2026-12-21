package com.ricemill.management.security;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.ricemill.management.security.entity.User;
import com.ricemill.management.security.enums.RoleName;
import com.ricemill.management.security.repository.UserRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@TestPropertySource(properties = "app.security.admin-setup-key=test-setup-key-12345")
@Transactional
class BootstrapAdminIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private UserRepository userRepository;

    private String bootstrapJson(String setupKey, String username, String password,
                                 String email, String fullName) {
        return "{"
                + "\"setupKey\":\"" + setupKey + "\","
                + "\"username\":\"" + username + "\","
                + "\"password\":\"" + password + "\","
                + "\"email\":\"" + email + "\","
                + "\"fullName\":\"" + fullName + "\""
                + "}";
    }

    @Test
    void successfulFirstAdminRegistration() throws Exception {
        String body = bootstrapJson("test-setup-key-12345", "bootstrapadmin", "StrongPass@123",
                "bootstrap@rm.local", "Bootstrap Admin");

        mockMvc.perform(post("/api/v1/auth/bootstrap-admin")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isCreated());

        User user = userRepository.findByUsername("bootstrapadmin").orElseThrow();
        assertEquals("bootstrapadmin", user.getUsername());
        assertEquals("bootstrap@rm.local", user.getEmail());
        assertTrue(user.getIsActive());
        assertEquals(1, user.getRoles().size());
        assertTrue(user.getRoles().stream().anyMatch(r -> r.getName() == RoleName.ADMIN));
    }

    @Test
    void invalidSetupKeyReturns401() throws Exception {
        String body = bootstrapJson("wrong-key", "admin2", "StrongPass@123",
                "admin2@rm.local", "Admin2");

        mockMvc.perform(post("/api/v1/auth/bootstrap-admin")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void bootstrapRejectedAfterAdminExists() throws Exception {
        // First create an admin
        String body1 = bootstrapJson("test-setup-key-12345", "firstadmin", "StrongPass@123",
                "firstadmin@rm.local", "First Admin");
        mockMvc.perform(post("/api/v1/auth/bootstrap-admin")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body1))
                .andExpect(status().isCreated());

        // Second attempt should be rejected
        String body2 = bootstrapJson("test-setup-key-12345", "secondadmin", "StrongPass@123",
                "secondadmin@rm.local", "Second Admin");
        mockMvc.perform(post("/api/v1/auth/bootstrap-admin")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body2))
                .andExpect(status().isConflict());
    }

    @Test
    void passwordIsBcryptEncoded() throws Exception {
        String body = bootstrapJson("test-setup-key-12345", "bcryptadmin", "StrongPass@123",
                "bcrypt@rm.local", "Bcrypt Admin");

        mockMvc.perform(post("/api/v1/auth/bootstrap-admin")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isCreated());

        User user = userRepository.findByUsername("bcryptadmin").orElseThrow();
        String hash = user.getPasswordHash();
        assertNotNull(hash);
        assertTrue(hash.startsWith("$2a$") || hash.startsWith("$2b$"),
                "Password hash should be BCrypt encoded");
        assertEquals(60, hash.length(), "BCrypt hash should be 60 characters");
    }

    @Test
    void initialUserReceivesAdminRoleOnly() throws Exception {
        String body = bootstrapJson("test-setup-key-12345", "roleadmin", "StrongPass@123",
                "role@rm.local", "Role Admin");

        mockMvc.perform(post("/api/v1/auth/bootstrap-admin")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isCreated());

        User user = userRepository.findByUsername("roleadmin").orElseThrow();
        assertEquals(1, user.getRoles().size(), "Should have exactly one role");
        assertTrue(user.getRoles().stream().anyMatch(r -> r.getName() == RoleName.ADMIN),
                "Should have ADMIN role");
    }

    @Test
    void validationErrorsReturn400() throws Exception {
        // Missing setup key
        String body1 = "{\"username\":\"v\", \"password\":\"StrongPass@123\", \"email\":\"v@rm.local\"}";
        mockMvc.perform(post("/api/v1/auth/bootstrap-admin")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body1))
                .andExpect(status().isBadRequest());

        // Short password
        String body2 = bootstrapJson("test-setup-key-12345", "v2", "short", "v2@rm.local", "V2");
        mockMvc.perform(post("/api/v1/auth/bootstrap-admin")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body2))
                .andExpect(status().isBadRequest());

        // Invalid email
        String body3 = bootstrapJson("test-setup-key-12345", "v3", "StrongPass@123", "not-an-email", "V3");
        mockMvc.perform(post("/api/v1/auth/bootstrap-admin")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body3))
                .andExpect(status().isBadRequest());
    }
}