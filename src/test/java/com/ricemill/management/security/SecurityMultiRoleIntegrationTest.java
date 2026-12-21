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
class SecurityMultiRoleIntegrationTest {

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

    private org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder authGet(String path, String token) {
        return get(path).header("Authorization", "Bearer " + token);
    }

    @BeforeEach
    void seed() {
        if (userRepository.findByUsername("multi_admin").isEmpty()) {
            userService.createUser("multi_admin", "ma@rm.local", "MultiAdmin@123", "MultiAdmin",
                    Set.of(RoleName.ADMIN, RoleName.MANAGER));
        }
        if (userRepository.findByUsername("multi_op_acct").isEmpty()) {
            userService.createUser("multi_op_acct", "moa@rm.local", "MultiOpAcct@123", "MultiOpAcct",
                    Set.of(RoleName.OPERATOR, RoleName.ACCOUNTANT));
        }
        if (userRepository.findByUsername("single_mgr").isEmpty()) {
            userService.createUser("single_mgr", "sm@rm.local", "SingleMgr@123", "SingleMgr",
                    Set.of(RoleName.MANAGER));
        }
    }

    @Test
    void multiRoleUserCanMutateAccountingViaAccountantRole() throws Exception {
        String t = tokenFor("multi_op_acct", "MultiOpAcct@123");
        // ACCOUNTANT grants accounting mutation
        mockMvc.perform(post("/api/v1/accounting/accounts")
                        .header("Authorization", "Bearer " + t)
                        .param("accountCode", "MULTI1")
                        .param("accountName", "Multi Test")
                        .param("accountType", "ASSET"))
                .andExpect(status().isCreated());
        // OPERATOR grants operational read
        mockMvc.perform(authGet("/api/v1/farmers", t))
                .andExpect(status().isOk());
    }

    @Test
    void permissionsNotGrantedByAnyRoleRemainDenied() throws Exception {
        String t = tokenFor("single_mgr", "SingleMgr@123");
        // MANAGER cannot mutate accounting (only ACCOUNTANT can)
        mockMvc.perform(post("/api/v1/accounting/accounts")
                        .header("Authorization", "Bearer " + t)
                        .param("accountCode", "DENIED1")
                        .param("accountName", "Denied Test")
                        .param("accountType", "ASSET"))
                .andExpect(status().isForbidden());
        // MANAGER cannot access user management (only ADMIN can)
        mockMvc.perform(authGet("/api/v1/users", t))
                .andExpect(status().isForbidden());
        // MANAGER cannot access dashboard accounting (only ACCOUNTANT/ADMIN)
        // Actually manager can read accounting, but let's verify operator restrictions
        String opToken = tokenFor("multi_op_acct", "MultiOpAcct@123");
        // OPERATOR+ACCOUNTANT cannot access user management
        mockMvc.perform(authGet("/api/v1/users", opToken))
                .andExpect(status().isForbidden());
    }

    @Test
    void managerAccountingReadOnlyRestriction() throws Exception {
        String t = tokenFor("single_mgr", "SingleMgr@123");
        // MANAGER can read accounting
        mockMvc.perform(authGet("/api/v1/accounting/accounts", t))
                .andExpect(status().isOk());
        // MANAGER cannot mutate accounting
        mockMvc.perform(post("/api/v1/accounting/accounts")
                        .header("Authorization", "Bearer " + t)
                        .param("accountCode", "MGR_MUTATE")
                        .param("accountName", "Mgr Mutate Test")
                        .param("accountType", "ASSET"))
                .andExpect(status().isForbidden());
    }

}
