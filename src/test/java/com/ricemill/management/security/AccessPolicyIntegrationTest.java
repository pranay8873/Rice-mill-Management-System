package com.ricemill.management.security;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.ricemill.management.farmer.repository.FarmerRepository;
import com.ricemill.management.security.enums.RoleName;
import com.ricemill.management.security.repository.UserRepository;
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

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
class AccessPolicyIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private UserService userService;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private FarmerRepository farmerRepository;

    @BeforeEach
    void seedAdmin() {
        if (userRepository.findByUsername("policyadmin").isEmpty()) {
            userService.createUser("policyadmin", "policyadmin@rm.local", "AdminPass@123",
                    "Policy Admin", Set.of(RoleName.ADMIN));
        }
    }

    private String login(String username, String password) throws Exception {
        MvcResult result = mockMvc.perform(post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_FORM_URLENCODED)
                        .param("username", username)
                        .param("password", password))
                .andExpect(status().isOk())
                .andReturn();
        JsonNode json = objectMapper.readTree(result.getResponse().getContentAsString());
        return json.path("data").asText();
    }

    @Test
    void publicFarmerRegistrationCreatesFarmerOnlyWithoutUserAccount() throws Exception {
        long initialUsers = userRepository.count();

        String body = "{"
                + "\"fullName\":\"Ramesh Reddy\","
                + "\"phoneNumber\":\"9876501234\","
                + "\"village\":\"Miryalaguda\","
                + "\"district\":\"Nalgonda\","
                + "\"state\":\"Telangana\","
                + "\"pinCode\":\"508207\""
                + "}";

        mockMvc.perform(post("/api/v1/public/farmers/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.farmerCode").exists())
                .andExpect(jsonPath("$.data.id").doesNotExist());

        assertTrue(farmerRepository.existsByPhoneNumber("9876501234"));
        assertEquals(initialUsers, userRepository.count(), "Public farmer registration must never create a User login account");

        // Duplicate phone must return 409 Conflict
        mockMvc.perform(post("/api/v1/public/farmers/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isConflict());
    }

    @Test
    void publicCannotAccessPrivateFarmerEndpoints() throws Exception {
        mockMvc.perform(get("/api/v1/farmers")).andExpect(status().isUnauthorized());
        mockMvc.perform(get("/api/v1/farmers/active")).andExpect(status().isUnauthorized());
        mockMvc.perform(get("/api/v1/farmers/search").param("name", "Ravi")).andExpect(status().isUnauthorized());
        mockMvc.perform(get("/api/v1/farmers/1")).andExpect(status().isUnauthorized());
        mockMvc.perform(put("/api/v1/farmers/1")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"fullName\":\"Ravi\",\"phoneNumber\":\"9876500001\"}"))
                .andExpect(status().isUnauthorized());
        mockMvc.perform(patch("/api/v1/farmers/1/deactivate")).andExpect(status().isUnauthorized());
        mockMvc.perform(post("/api/v1/farmers")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"fullName\":\"Ravi\",\"phoneNumber\":\"9876500001\"}"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void publicAdminSetupEndpointsAreNoLongerPublic() throws Exception {
        mockMvc.perform(get("/api/v1/auth/setup/status"))
                .andExpect(status().isUnauthorized());
        mockMvc.perform(post("/api/v1/auth/setup/register-admin")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void adminCannotCreateAdminViaStaffEndpoint() throws Exception {
        String adminToken = login("policyadmin", "AdminPass@123");

        String body = "{"
                + "\"fullName\":\"Sneaky Admin\","
                + "\"username\":\"sneakyadmin\","
                + "\"email\":\"sneaky@rm.local\","
                + "\"phoneNumber\":\"+919999900001\","
                + "\"role\":\"ADMIN\","
                + "\"temporaryPassword\":\"TempPass@123\""
                + "}";

        mockMvc.perform(post("/api/v1/users")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isBadRequest());
    }

    @Test
    void adminCreatesStaffWithForcedPasswordChangeEnforcedOnBackend() throws Exception {
        String adminToken = login("policyadmin", "AdminPass@123");

        String body = "{"
                + "\"fullName\":\"Suresh Operator\","
                + "\"username\":\"sureshop\","
                + "\"email\":\"suresh@rm.local\","
                + "\"phoneNumber\":\"+919876511111\","
                + "\"role\":\"OPERATOR\","
                + "\"temporaryPassword\":\"TempPass@123\""
                + "}";

        mockMvc.perform(post("/api/v1/users")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.mustChangePassword").value(true))
                .andExpect(jsonPath("$.data.passwordHash").doesNotExist());

        // Staff logs in with temporary password
        String staffToken = login("sureshop", "TempPass@123");

        // /me is allowed and exposes mustChangePassword=true
        mockMvc.perform(get("/api/v1/auth/me")
                        .header("Authorization", "Bearer " + staffToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.mustChangePassword").value(true));

        // Business endpoints are blocked on the backend until password is changed
        mockMvc.perform(get("/api/v1/farmers")
                        .header("Authorization", "Bearer " + staffToken))
                .andExpect(status().isForbidden());

        // Staff changes temporary password
        mockMvc.perform(post("/api/v1/auth/change-password")
                        .header("Authorization", "Bearer " + staffToken)
                        .param("currentPassword", "TempPass@123")
                        .param("newPassword", "NewSecurePass@456"))
                .andExpect(status().isOk());

        // Old token is invalidated
        mockMvc.perform(get("/api/v1/auth/me")
                        .header("Authorization", "Bearer " + staffToken))
                .andExpect(status().isUnauthorized());

        // Login with new password succeeds and unlocks business endpoints
        String freshToken = login("sureshop", "NewSecurePass@456");
        mockMvc.perform(get("/api/v1/auth/me")
                        .header("Authorization", "Bearer " + freshToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.mustChangePassword").value(false));

        mockMvc.perform(get("/api/v1/farmers")
                        .header("Authorization", "Bearer " + freshToken))
                .andExpect(status().isOk());

        // Staff still cannot access ADMIN-only user management
        mockMvc.perform(get("/api/v1/users")
                        .header("Authorization", "Bearer " + freshToken))
                .andExpect(status().isForbidden());
    }
}
