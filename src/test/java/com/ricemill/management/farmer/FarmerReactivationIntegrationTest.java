package com.ricemill.management.farmer;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.ricemill.management.farmer.entity.Farmer;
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

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
class FarmerReactivationIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private FarmerRepository farmerRepository;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private UserService userService;

    @BeforeEach
    void seedUsers() {
        if (userRepository.findByUsername("react_admin").isEmpty()) {
            userService.createUser("react_admin", "react_admin@rm.local", "Admin@123", "Admin", Set.of(RoleName.ADMIN));
        }
        if (userRepository.findByUsername("react_mgr").isEmpty()) {
            userService.createUser("react_mgr", "react_mgr@rm.local", "Mgr@1234", "Manager", Set.of(RoleName.MANAGER));
        }
        if (userRepository.findByUsername("react_op").isEmpty()) {
            userService.createUser("react_op", "react_op@rm.local", "Op@12345", "Operator", Set.of(RoleName.OPERATOR));
        }
        if (userRepository.findByUsername("react_acct").isEmpty()) {
            userService.createUser("react_acct", "react_acct@rm.local", "Acct@123", "Accountant", Set.of(RoleName.ACCOUNTANT));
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

    private Farmer createInactiveFarmer(String code, String phone) {
        Farmer farmer = new Farmer();
        farmer.setFarmerCode(code);
        farmer.setFullName("Inactive Test Farmer");
        farmer.setPhoneNumber(phone);
        farmer.setActive(false);
        return farmerRepository.saveAndFlush(farmer);
    }

    @Test
    void adminManagerAndOperatorCanReactivateInactiveFarmer() throws Exception {
        String adminToken = login("react_admin", "Admin@123");
        Farmer f1 = createInactiveFarmer("FRM900001", "9876590001");
        mockMvc.perform(patch("/api/v1/farmers/" + f1.getId() + "/activate")
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.active").value(true));
        assertTrue(farmerRepository.findById(f1.getId()).orElseThrow().getActive());

        String mgrToken = login("react_mgr", "Mgr@1234");
        Farmer f2 = createInactiveFarmer("FRM900002", "9876590002");
        mockMvc.perform(patch("/api/v1/farmers/" + f2.getId() + "/activate")
                        .header("Authorization", "Bearer " + mgrToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.active").value(true));

        String opToken = login("react_op", "Op@12345");
        Farmer f3 = createInactiveFarmer("FRM900003", "9876590003");
        mockMvc.perform(patch("/api/v1/farmers/" + f3.getId() + "/activate")
                        .header("Authorization", "Bearer " + opToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.active").value(true));
    }

    @Test
    void accountantCannotReactivateFarmer() throws Exception {
        String acctToken = login("react_acct", "Acct@123");
        Farmer f = createInactiveFarmer("FRM900004", "9876590004");
        mockMvc.perform(patch("/api/v1/farmers/" + f.getId() + "/activate")
                        .header("Authorization", "Bearer " + acctToken))
                .andExpect(status().isForbidden());
        assertEquals(false, farmerRepository.findById(f.getId()).orElseThrow().getActive());
    }

    @Test
    void alreadyActiveAndMissingFarmerHandledProperly() throws Exception {
        String adminToken = login("react_admin", "Admin@123");
        Farmer active = new Farmer();
        active.setFarmerCode("FRM900005");
        active.setFullName("Active Farmer");
        active.setPhoneNumber("9876590005");
        active.setActive(true);
        active = farmerRepository.saveAndFlush(active);

        mockMvc.perform(patch("/api/v1/farmers/" + active.getId() + "/activate")
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isConflict());

        mockMvc.perform(patch("/api/v1/farmers/999999/activate")
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isNotFound());
    }
}
