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

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
class SecurityAuthorizationIntegrationTest {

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
        if (userRepository.findByUsername("manager1").isEmpty()) {
            userService.createUser("manager1", "mgr@rm.local", "Mgr@123", "Manager", Set.of(RoleName.MANAGER));
        }
        if (userRepository.findByUsername("acct1").isEmpty()) {
            userService.createUser("acct1", "acct@rm.local", "Acct@123", "Acct", Set.of(RoleName.ACCOUNTANT));
        }
        if (userRepository.findByUsername("op1").isEmpty()) {
            userService.createUser("op1", "op@rm.local", "Op@123", "Op", Set.of(RoleName.OPERATOR));
        }
        if (userRepository.findByUsername("multi1").isEmpty()) {
            userService.createUser("multi1", "multi@rm.local", "Multi@123", "Multi",
                    Set.of(RoleName.MANAGER, RoleName.ACCOUNTANT));
        }
    }

    private org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder authGet(String path, String token) {
        return get(path).header("Authorization", "Bearer " + token);
    }

    @Test
    void unauthenticatedReturns401OnProtectedEndpoint() throws Exception {
        mockMvc.perform(get("/api/v1/farmers"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void adminCanAccessUsersEndpoint() throws Exception {
        String t = tokenFor("admin", "Admin@123");
        mockMvc.perform(authGet("/api/v1/users", t))
                .andExpect(status().isOk());
    }

    @Test
    void nonAdminCannotAccessUsersEndpoint() throws Exception {
        for (String[] u : new String[][]{{"manager1","Mgr@123"},{"acct1","Acct@123"},{"op1","Op@123"}}) {
            String t = tokenFor(u[0], u[1]);
            mockMvc.perform(authGet("/api/v1/users", t))
                    .andExpect(status().isForbidden());
        }
    }

    @Test
    void managerCanReadAccounting() throws Exception {
        String t = tokenFor("manager1", "Mgr@123");
        mockMvc.perform(authGet("/api/v1/accounting/accounts", t))
                .andExpect(status().isOk());
    }

    @Test
    void accountantCanMutateAccounting() throws Exception {
        String t = tokenFor("acct1", "Acct@123");
        mockMvc.perform(post("/api/v1/accounting/accounts")
                        .header("Authorization", "Bearer " + t)
                        .param("accountCode", "ACC1")
                        .param("accountName", "Test")
                        .param("accountType", "ASSET"))
                .andExpect(status().isCreated());
    }

    @Test
    void managerCannotMutateAccounting() throws Exception {
        String t = tokenFor("manager1", "Mgr@123");
        mockMvc.perform(post("/api/v1/accounting/accounts")
                        .header("Authorization", "Bearer " + t)
                        .param("accountCode", "ACC2")
                        .param("accountName", "Test2")
                        .param("accountType", "ASSET"))
                .andExpect(status().isForbidden());
    }

    @Test
    void operatorCannotAccessAccounting() throws Exception {
        String t = tokenFor("op1", "Op@123");
        mockMvc.perform(authGet("/api/v1/accounting/accounts", t))
                .andExpect(status().isForbidden());
    }

    @Test
    void operatorCanAccessOperationalEndpoints() throws Exception {
        String t = tokenFor("op1", "Op@123");
        mockMvc.perform(authGet("/api/v1/farmers", t))
                .andExpect(status().isOk());
    }

    @Test
    void accountantOperationalReadOnly() throws Exception {
        String t = tokenFor("acct1", "Acct@123");
        // read allowed
        mockMvc.perform(authGet("/api/v1/farmers", t))
                .andExpect(status().isOk());
        // write forbidden
        mockMvc.perform(post("/api/v1/farmers")
                        .header("Authorization", "Bearer " + t)
                        .contentType(org.springframework.http.MediaType.APPLICATION_JSON)
                        .content("{\"fullName\":\"Test Farmer\",\"phoneNumber\":\"9876543210\",\"village\":\"V\",\"district\":\"D\",\"state\":\"S\",\"pinCode\":\"505301\"}"))
                .andExpect(status().isForbidden());
    }

    @Test
    void multiRoleCombinationWorks() throws Exception {
        String t = tokenFor("multi1", "Multi@123");
        // manager+accountant can read accounting
        mockMvc.perform(authGet("/api/v1/accounting/accounts", t))
                .andExpect(status().isOk());
        // and operational read
        mockMvc.perform(authGet("/api/v1/farmers", t))
                .andExpect(status().isOk());
    }

    @Test
    void operatorCannotAccessDashboardAccounting() throws Exception {
        String t = tokenFor("op1", "Op@123");
        mockMvc.perform(authGet("/api/v1/dashboard/accounting", t))
                .andExpect(status().isForbidden());
    }

    @Test
    void accountantCanAccessDashboardAccounting() throws Exception {
        String t = tokenFor("acct1", "Acct@123");
        mockMvc.perform(authGet("/api/v1/dashboard/accounting", t))
                .andExpect(status().isOk());
    }
}
