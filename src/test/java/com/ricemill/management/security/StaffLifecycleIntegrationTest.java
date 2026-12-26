package com.ricemill.management.security;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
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
class StaffLifecycleIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private UserService userService;

    @Autowired
    private UserRepository userRepository;

    @BeforeEach
    void seedAdmin() {
        if (userRepository.findByUsername("lifecycle_admin").isEmpty()) {
            userService.createUser("lifecycle_admin", "lifecycle_admin@rm.local", "AdminPass@123",
                    "Lifecycle Admin", Set.of(RoleName.ADMIN));
        }
    }

    private String login(String username, String password) throws Exception {
        MvcResult result = mockMvc.perform(post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_FORM_URLENCODED)
                        .param("username", username)
                        .param("password", password))
                .andExpect(status().isOk())
                .andReturn();
        return objectMapper.readTree(result.getResponse().getContentAsString()).path("data").asText();
    }

    private Long createStaff(String adminToken, String username, String email, String phone, String role, String tempPass)
            throws Exception {
        String body = "{"
                + "\"fullName\":\"Staff " + username + "\","
                + "\"username\":\"" + username + "\","
                + "\"email\":\"" + email + "\","
                + "\"phoneNumber\":\"" + phone + "\","
                + "\"role\":\"" + role + "\","
                + "\"temporaryPassword\":\"" + tempPass + "\""
                + "}";
        MvcResult result = mockMvc.perform(post("/api/v1/users")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.mustChangePassword").value(true))
                .andExpect(jsonPath("$.data.passwordHash").doesNotExist())
                .andReturn();
        JsonNode json = objectMapper.readTree(result.getResponse().getContentAsString());
        return json.path("data").path("id").asLong();
    }

    @Test
    void fullStaffLifecycleForAllThreePermittedRoles() throws Exception {
        String adminToken = login("lifecycle_admin", "AdminPass@123");

        Long mgrId = createStaff(adminToken, "mgr_life", "mgr_life@rm.local", "+919800000001", "MANAGER", "TempMgr@123");
        Long acctId = createStaff(adminToken, "acct_life", "acct_life@rm.local", "+919800000002", "ACCOUNTANT", "TempAcct@123");
        Long opId = createStaff(adminToken, "op_life", "op_life@rm.local", "+919800000003", "OPERATOR", "TempOp@123");

        assertNotNull(mgrId);
        assertNotNull(acctId);
        assertNotNull(opId);

        // First login with temporary password forces change before accessing modules
        String opTempToken = login("op_life", "TempOp@123");
        mockMvc.perform(get("/api/v1/farmers").header("Authorization", "Bearer " + opTempToken))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/api/v1/dashboard/overview").header("Authorization", "Bearer " + opTempToken))
                .andExpect(status().isForbidden());

        // Change temporary password
        mockMvc.perform(post("/api/v1/auth/change-password")
                        .header("Authorization", "Bearer " + opTempToken)
                        .param("currentPassword", "TempOp@123")
                        .param("newPassword", "OpPermanent@456"))
                .andExpect(status().isOk());

        // Old temporary password no longer works
        mockMvc.perform(post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_FORM_URLENCODED)
                        .param("username", "op_life")
                        .param("password", "TempOp@123"))
                .andExpect(status().isUnauthorized());

        // Login with new password works and unlocks authorized endpoints
        String opToken = login("op_life", "OpPermanent@456");
        mockMvc.perform(get("/api/v1/farmers").header("Authorization", "Bearer " + opToken))
                .andExpect(status().isOk());

        // Staff cannot access ADMIN-only endpoints or elevate themselves
        mockMvc.perform(get("/api/v1/users").header("Authorization", "Bearer " + opToken))
                .andExpect(status().isForbidden());
        mockMvc.perform(post("/api/v1/users")
                        .header("Authorization", "Bearer " + opToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"fullName\":\"X\",\"username\":\"x1\",\"email\":\"x1@rm.local\",\"phoneNumber\":\"9800000099\",\"role\":\"OPERATOR\",\"temporaryPassword\":\"TempPass@123\"}"))
                .andExpect(status().isForbidden());
        mockMvc.perform(patch("/api/v1/users/" + opId + "/role")
                        .header("Authorization", "Bearer " + opToken)
                        .param("roles", "ADMIN"))
                .andExpect(status().isForbidden());
        mockMvc.perform(patch("/api/v1/users/" + mgrId + "/reset-password")
                        .header("Authorization", "Bearer " + opToken)
                        .param("newPassword", "Hacked@1234"))
                .andExpect(status().isForbidden());

        // ADMIN can change permitted staff role, but cannot assign ADMIN or FARMER
        mockMvc.perform(patch("/api/v1/users/" + opId + "/role")
                        .header("Authorization", "Bearer " + adminToken)
                        .param("roles", "MANAGER"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.roles[0].name").value("MANAGER"));

        mockMvc.perform(patch("/api/v1/users/" + opId + "/role")
                        .header("Authorization", "Bearer " + adminToken)
                        .param("roles", "ADMIN"))
                .andExpect(status().isBadRequest());

        mockMvc.perform(patch("/api/v1/users/" + opId + "/role")
                        .header("Authorization", "Bearer " + adminToken)
                        .param("roles", "FARMER"))
                .andExpect(status().isBadRequest());

        // ADMIN resets password -> forces password change again and invalidates old token
        mockMvc.perform(patch("/api/v1/users/" + opId + "/reset-password")
                        .header("Authorization", "Bearer " + adminToken)
                        .param("newPassword", "ResetTemp@789"))
                .andExpect(status().isOk());

        mockMvc.perform(get("/api/v1/farmers").header("Authorization", "Bearer " + opToken))
                .andExpect(status().isUnauthorized());

        // ADMIN deactivates staff -> deactivated user cannot log in
        mockMvc.perform(patch("/api/v1/users/" + opId + "/deactivate")
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.isActive").value(false));

        assertFalse(userRepository.findById(opId).orElseThrow().getIsActive());

        mockMvc.perform(post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_FORM_URLENCODED)
                        .param("username", "op_life")
                        .param("password", "ResetTemp@789"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void duplicateEmailUsernameOrPhoneRejectedOnCreate() throws Exception {
        String adminToken = login("lifecycle_admin", "AdminPass@123");
        createStaff(adminToken, "dup_staff", "dup_staff@rm.local", "+919811111111", "OPERATOR", "TempPass@123");

        mockMvc.perform(post("/api/v1/users")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"fullName\":\"Dup\",\"username\":\"dup_staff\",\"email\":\"other@rm.local\",\"phoneNumber\":\"+919822222222\",\"role\":\"OPERATOR\",\"temporaryPassword\":\"TempPass@123\"}"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.errors.username").exists());

        mockMvc.perform(post("/api/v1/users")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"fullName\":\"Dup\",\"username\":\"other_staff\",\"email\":\"dup_staff@rm.local\",\"phoneNumber\":\"+919822222222\",\"role\":\"OPERATOR\",\"temporaryPassword\":\"TempPass@123\"}"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.errors.email").exists());

        mockMvc.perform(post("/api/v1/users")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"fullName\":\"Dup\",\"username\":\"other_staff2\",\"email\":\"other2@rm.local\",\"phoneNumber\":\"+919811111111\",\"role\":\"OPERATOR\",\"temporaryPassword\":\"TempPass@123\"}"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.errors.phoneNumber").exists());
    }

    @Test
    void adminReactivatesInactiveStaffPreservingRoleAndPasswordPolicyAndRejectingOldTokens() throws Exception {
        String adminToken = login("lifecycle_admin", "AdminPass@123");

        Long staffId = createStaff(adminToken, "react_staff", "react_staff@rm.local",
                "+919833333333", "MANAGER", "TempReact@123");

        // Capture pre-deactivation access token AND refreshToken cookie
        MvcResult loginResult = mockMvc.perform(post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_FORM_URLENCODED)
                        .param("username", "react_staff")
                        .param("password", "TempReact@123"))
                .andExpect(status().isOk())
                .andReturn();
        String oldAccessToken = objectMapper.readTree(loginResult.getResponse().getContentAsString())
                .path("data").asText();
        jakarta.servlet.http.Cookie refreshCookie = loginResult.getResponse().getCookie("refreshToken");

        // Already-active account returns 409 Conflict
        mockMvc.perform(patch("/api/v1/users/" + staffId + "/activate")
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isConflict());

        // Unknown user ID returns 404 Not Found
        mockMvc.perform(patch("/api/v1/users/999999/activate")
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isNotFound());

        // Deactivate staff -> cannot login
        mockMvc.perform(patch("/api/v1/users/" + staffId + "/deactivate")
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.isActive").value(false));

        mockMvc.perform(post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_FORM_URLENCODED)
                        .param("username", "react_staff")
                        .param("password", "TempReact@123"))
                .andExpect(status().isUnauthorized());

        // Non-admin user cannot reactivate staff (403)
        Long opId = createStaff(adminToken, "other_op_auth", "other_op_auth@rm.local",
                "+919844444444", "OPERATOR", "TempOp@123");
        String opTempToken = login("other_op_auth", "TempOp@123");
        mockMvc.perform(post("/api/v1/auth/change-password")
                        .header("Authorization", "Bearer " + opTempToken)
                        .param("currentPassword", "TempOp@123")
                        .param("newPassword", "OpValid@12345"))
                .andExpect(status().isOk());
        String opActiveToken = login("other_op_auth", "OpValid@12345");
        assertNotNull(opId);

        mockMvc.perform(patch("/api/v1/users/" + staffId + "/activate")
                        .header("Authorization", "Bearer " + opActiveToken))
                .andExpect(status().isForbidden());

        // ADMIN reactivates -> preserves role & mustChangePassword=true & bumps tokenVersion
        mockMvc.perform(patch("/api/v1/users/" + staffId + "/activate")
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.isActive").value(true))
                .andExpect(jsonPath("$.data.mustChangePassword").value(true))
                .andExpect(jsonPath("$.data.roles[0].name").value("MANAGER"))
                .andExpect(jsonPath("$.data.passwordHash").doesNotExist());

        // Old access token remains INVALID after reactivation
        mockMvc.perform(get("/api/v1/auth/me")
                        .header("Authorization", "Bearer " + oldAccessToken))
                .andExpect(status().isUnauthorized());

        // Old refresh token remains REVOKED after reactivation
        if (refreshCookie != null) {
            mockMvc.perform(post("/api/v1/auth/refresh")
                            .with(org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf())
                            .cookie(refreshCookie))
                    .andExpect(status().isUnauthorized());
        }

        // Reactivated user CAN log in with existing valid credentials
        String newAccessToken = login("react_staff", "TempReact@123");

        // Existing mustChangePassword=true remains enforced on backend
        mockMvc.perform(get("/api/v1/auth/me")
                        .header("Authorization", "Bearer " + newAccessToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.mustChangePassword").value(true))
                .andExpect(jsonPath("$.data.roles[0].name").value("MANAGER"));

        mockMvc.perform(get("/api/v1/farmers")
                        .header("Authorization", "Bearer " + newAccessToken))
                .andExpect(status().isForbidden());
    }
}
