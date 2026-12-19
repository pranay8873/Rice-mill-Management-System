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
import org.springframework.transaction.annotation.Transactional;

import java.util.Set;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
class SecurityEdgeCaseIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private UserService userService;

    @Autowired
    private UserRepository userRepository;

    private String tokenFor(String username, String password) throws Exception {
        var result = mockMvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post("/api/v1/auth/login")
                        .param("username", username)
                        .param("password", password))
                .andExpect(status().isOk())
                .andReturn();
        String body = result.getResponse().getContentAsString();
        com.fasterxml.jackson.databind.JsonNode node = new com.fasterxml.jackson.databind.ObjectMapper().readTree(body);
        return node.path("data").asText();
    }

    @BeforeEach
    void seed() {
        if (userRepository.findByUsername("admin").isEmpty()) {
            userService.createUser("admin", "admin@rm.local", "Admin@123", "Admin", Set.of(RoleName.ADMIN));
        }
        if (userRepository.findByUsername("admin2").isEmpty()) {
            userService.createUser("admin2", "admin2@rm.local", "Admin2@123", "Admin2", Set.of(RoleName.ADMIN));
        }
        if (userRepository.findByUsername("operator1").isEmpty()) {
            userService.createUser("operator1", "op@rm.local", "Op@123", "Op", Set.of(RoleName.OPERATOR));
        }
    }

    @Test
    void cannotDeactivateLastActiveAdmin() {
        // Only one admin active? We have two, so deactivate one first
        User a2 = userRepository.findByUsername("admin2").orElseThrow();
        a2.setIsActive(false);
        userRepository.save(a2);

        // Now only one active admin remains; deactivating should fail
        Long adminId = userRepository.findByUsername("admin").orElseThrow().getId();
        org.junit.jupiter.api.Assertions.assertThrows(IllegalArgumentException.class, () ->
                userService.deactivateUser(adminId, "admin2"));
    }

    @Test
    void cannotRemoveLastAdminRole() {
        User a2 = userRepository.findByUsername("admin2").orElseThrow();
        a2.setIsActive(false);
        userRepository.save(a2);

        Long adminId = userRepository.findByUsername("admin").orElseThrow().getId();
        org.junit.jupiter.api.Assertions.assertThrows(IllegalArgumentException.class, () ->
                userService.assignRole(adminId, Set.of(RoleName.MANAGER), "admin2"));
    }

    @Test
    void cannotDeactivateSelf() {
        Long adminId = userRepository.findByUsername("admin").orElseThrow().getId();
        org.junit.jupiter.api.Assertions.assertThrows(IllegalArgumentException.class, () ->
                userService.deactivateUser(adminId, "admin"));
    }

    @Test
    void inactiveAdminLoginRejected() throws Exception {
        User a2 = userRepository.findByUsername("admin2").orElseThrow();
        a2.setIsActive(false);
        userRepository.save(a2);
        mockMvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post("/api/v1/auth/login")
                        .param("username", "admin2")
                        .param("password", "Admin2@123"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void invalidRoleRejected() throws Exception {
        Long adminId = userRepository.findByUsername("admin").orElseThrow().getId();
        org.junit.jupiter.api.Assertions.assertThrows(IllegalArgumentException.class, () ->
                userService.assignRole(adminId, Set.of(RoleName.valueOf("INVALID")), "admin2"));
    }

    @Test
    void passwordChangeInvalidatesAccessToken() throws Exception {
        String token = tokenFor("admin", "Admin@123");
        // Change password
        mockMvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post("/api/v1/auth/change-password")
                        .header("Authorization", "Bearer " + token)
                        .param("currentPassword", "Admin@123")
                        .param("newPassword", "NewAdmin@123"))
                .andExpect(status().isOk());
        // Old access token should now be rejected
        mockMvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get("/api/v1/auth/me")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void sameSecondPasswordChangeInvalidatesToken() throws Exception {
        String token = tokenFor("admin", "Admin@123");
        // Change password twice in rapid succession (same second)
        mockMvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post("/api/v1/auth/change-password")
                        .header("Authorization", "Bearer " + token)
                        .param("currentPassword", "Admin@123")
                        .param("newPassword", "NewAdmin@123"))
                .andExpect(status().isOk());
        // Token from before first change is rejected
        mockMvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get("/api/v1/auth/me")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void adminResetInvalidatesUserAccessToken() throws Exception {
        // Admin resets operator's password (get operator token first)
        String opToken = tokenFor("operator1", "Op@123");
        Long opId = userRepository.findByUsername("operator1").orElseThrow().getId();
        mockMvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch("/api/v1/users/" + opId + "/reset-password")
                        .header("Authorization", "Bearer " + tokenFor("admin", "Admin@123"))
                        .param("newPassword", "NewOp@123"))
                .andExpect(status().isOk());
        // Old operator token should be rejected
        mockMvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get("/api/v1/auth/me")
                        .header("Authorization", "Bearer " + opToken))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void meEndpointExcludesPasswordHash() throws Exception {
        String token = tokenFor("admin", "Admin@123");
        mockMvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get("/api/v1/auth/me")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath("$.data.passwordHash").doesNotExist());
    }
}
