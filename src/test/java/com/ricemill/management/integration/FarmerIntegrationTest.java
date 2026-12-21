package com.ricemill.management.integration;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.security.test.context.support.WithMockUser;

import java.util.Map;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * End-to-end test of the Farmer workflow through the real HTTP layer, service, mapper and
 * persistence layers, against the isolated H2 test profile. Each test runs in a transaction that
 * is rolled back, so tests are independent and never touch the development database.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
@WithMockUser(roles = "MANAGER")
class FarmerIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Test
    void completeFarmerLifecycle() throws Exception {
        long farmerId = createFarmer("Ravi Kumar", "9876543210");

        mockMvc.perform(get("/api/v1/farmers/{id}", farmerId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.fullName").value("Ravi Kumar"))
                .andExpect(jsonPath("$.data.farmerCode").value("FRM000001"))
                .andExpect(jsonPath("$.data.active").value(true));

        mockMvc.perform(put("/api/v1/farmers/{id}", farmerId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(
                                farmerBody("Ravi Kumar Reddy", "9876543210"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.fullName").value("Ravi Kumar Reddy"));

        mockMvc.perform(get("/api/v1/farmers/search").param("name", "Reddy"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.length()").value(1))
                .andExpect(jsonPath("$.data[0].id").value(farmerId));

        mockMvc.perform(patch("/api/v1/farmers/{id}/deactivate", farmerId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.active").value(false));

        mockMvc.perform(get("/api/v1/farmers/active"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.length()").value(0));
    }

    @Test
    void duplicatePhoneNumberIsRejected() throws Exception {
        createFarmer("Ravi Kumar", "9876543210");

        mockMvc.perform(post("/api/v1/farmers")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(
                                farmerBody("Suresh Rao", "9876543210"))))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.status").value(409));
    }

    @Test
    void missingFarmerReturns404() throws Exception {
        mockMvc.perform(get("/api/v1/farmers/99999"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404));
    }

    @Test
    void inactiveFarmerCannotBeUsedForProcurement() throws Exception {
        long farmerId = createFarmer("Ravi Kumar", "9876543210");

        mockMvc.perform(patch("/api/v1/farmers/{id}/deactivate", farmerId))
                .andExpect(status().isOk());

        mockMvc.perform(post("/api/v1/procurements")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "farmerId", farmerId,
                                "procurementDate", "2026-01-15",
                                "paddyVariety", "BPT 5204",
                                "grossWeight", 1000.0,
                                "tareWeight", 0.0,
                                "pricePerKg", 20.0))))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.message").value(
                        "Farmer with id '" + farmerId + "' is inactive and cannot be used for procurement"));
    }

    @Test
    void invalidFarmerPayloadReturns400() throws Exception {
        mockMvc.perform(post("/api/v1/farmers")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(
                                farmerBody("A", "12345"))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.fullName").exists())
                .andExpect(jsonPath("$.errors.phoneNumber").exists());
    }

    private long createFarmer(String fullName, String phoneNumber) throws Exception {
        String body = mockMvc.perform(post("/api/v1/farmers")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(farmerBody(fullName, phoneNumber))))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.fullName").value(fullName))
                .andReturn().getResponse().getContentAsString();

        JsonNode node = objectMapper.readTree(body);
        return node.path("data").path("id").asLong();
    }

    private Map<String, Object> farmerBody(String fullName, String phoneNumber) {
        return Map.of(
                "fullName", fullName,
                "phoneNumber", phoneNumber,
                "village", "Kothapalli",
                "mandal", "Rajanna Sircilla",
                "district", "Rajanna Sircilla",
                "state", "Telangana",
                "pinCode", "505301");
    }
}
