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

import java.util.HashMap;
import java.util.Map;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * End-to-end test of the Procurement workflow over the real HTTP, service and persistence layers
 * against the isolated H2 test profile. Each test rolls back its own transaction.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
@WithMockUser(roles = "MANAGER")
class ProcurementIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private com.ricemill.management.accounting.repository.AccountRepository accountRepository;

    @org.junit.jupiter.api.BeforeEach
    void setupAccounts() {
        createAccount("CASH-001", "Cash", com.ricemill.management.accounting.enums.AccountType.ASSET);
        createAccount("INV-001", "Paddy Inventory", com.ricemill.management.accounting.enums.AccountType.ASSET);
        createAccount("AP-001", "Accounts Payable", com.ricemill.management.accounting.enums.AccountType.LIABILITY);
    }

    private void createAccount(String code, String name, com.ricemill.management.accounting.enums.AccountType type) {
        com.ricemill.management.accounting.entity.Account account = new com.ricemill.management.accounting.entity.Account();
        account.setAccountCode(code);
        account.setAccountName(name);
        account.setAccountType(type);
        account.setCurrentBalance(java.math.BigDecimal.ZERO);
        account.setOpeningBalance(java.math.BigDecimal.ZERO);
        account.setIsActive(true);
        accountRepository.save(account);
    }

    @Test
    void createRetrieveAndVerifyCalculatedAmounts() throws Exception {
        long farmerId = createFarmer("Ravi Kumar", "9876543210");

        long procurementId = createProcurement(farmerId, 1000.0, 200.0, 25.50, 5000.0);

        mockMvc.perform(get("/api/v1/procurements/{id}", procurementId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.procurementCode").value("PROC-2026-0001"))
                .andExpect(jsonPath("$.data.netWeight").value(800.000))
                .andExpect(jsonPath("$.data.totalAmount").value(20400.00))
                .andExpect(jsonPath("$.data.balanceAmount").value(15400.00))
                .andExpect(jsonPath("$.data.paymentStatus").value("PARTIALLY_PAID"))
                .andExpect(jsonPath("$.data.farmerName").value("Ravi Kumar"));
    }

    @Test
    void updateRecalculatesAmounts() throws Exception {
        long farmerId = createFarmer("Ravi Kumar", "9876543210");
        long procurementId = createProcurement(farmerId, 1000.0, 200.0, 25.50, 5000.0);

        mockMvc.perform(put("/api/v1/procurements/{id}", procurementId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(
                                procurementBody(farmerId, 500.0, 100.0, 20.00, 8000.0))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.netWeight").value(400.000))
                .andExpect(jsonPath("$.data.totalAmount").value(8000.00))
                .andExpect(jsonPath("$.data.balanceAmount").value(0.00))
                .andExpect(jsonPath("$.data.paymentStatus").value("PAID"));
    }

    @Test
    void farmerSummaryAggregatesProcurements() throws Exception {
        long farmerId = createFarmer("Ravi Kumar", "9876543210");
        createProcurement(farmerId, 1000.0, 200.0, 25.50, 5000.0);
        createProcurement(farmerId, 600.0, 100.0, 25.00, 0.0);

        mockMvc.perform(get("/api/v1/procurements/farmer/{farmerId}/summary", farmerId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.farmerId").value(farmerId))
                .andExpect(jsonPath("$.data.totalProcurementCount").value(2))
                .andExpect(jsonPath("$.data.totalNetWeight").value(1300.000))
                .andExpect(jsonPath("$.data.totalProcurementAmount").value(32900.00))
                .andExpect(jsonPath("$.data.totalPaidAmount").value(5000.00))
                .andExpect(jsonPath("$.data.totalBalanceAmount").value(27900.00));
    }

    @Test
    void deactivatedProcurementIsNoLongerRetrievable() throws Exception {
        long farmerId = createFarmer("Ravi Kumar", "9876543210");
        long procurementId = createProcurement(farmerId, 1000.0, 200.0, 25.50, 5000.0);

        mockMvc.perform(patch("/api/v1/procurements/{id}/deactivate", procurementId))
                .andExpect(status().isOk());

        mockMvc.perform(get("/api/v1/procurements/{id}", procurementId))
                .andExpect(status().isNotFound());

        mockMvc.perform(get("/api/v1/procurements/farmer/{farmerId}", farmerId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.length()").value(0));
    }

    @Test
    void tareWeightGreaterThanGrossWeightIsRejected() throws Exception {
        long farmerId = createFarmer("Ravi Kumar", "9876543210");

        mockMvc.perform(post("/api/v1/procurements")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(
                                procurementBody(farmerId, 500.0, 600.0, 20.0, 0.0))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("Tare weight cannot exceed gross weight"));
    }

    @Test
    void paidAmountExceedingTotalIsRejected() throws Exception {
        long farmerId = createFarmer("Ravi Kumar", "9876543210");

        mockMvc.perform(post("/api/v1/procurements")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(
                                procurementBody(farmerId, 1000.0, 0.0, 20.0, 25000.0))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").exists());
    }

    @Test
    void dateRangeAndSearchEndpointsWork() throws Exception {
        long farmerId = createFarmer("Ravi Kumar", "9876543210");
        createProcurement(farmerId, 1000.0, 200.0, 25.50, 5000.0);

        mockMvc.perform(get("/api/v1/procurements/date-range")
                        .param("startDate", "2026-01-01")
                        .param("endDate", "2026-01-31"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.length()").value(1));

        mockMvc.perform(get("/api/v1/procurements/search").param("farmerName", "Ravi"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.length()").value(1));
    }

    private long createFarmer(String fullName, String phoneNumber) throws Exception {
        Map<String, Object> body = Map.of(
                "fullName", fullName,
                "phoneNumber", phoneNumber,
                "village", "Kothapalli",
                "district", "Rajanna Sircilla",
                "state", "Telangana");
        String response = mockMvc.perform(post("/api/v1/farmers")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(body)))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        return objectMapper.readTree(response).path("data").path("id").asLong();
    }

    private long createProcurement(long farmerId, double grossWeight, double tareWeight,
                                   double pricePerKg, double paidAmount) throws Exception {
        String response = mockMvc.perform(post("/api/v1/procurements")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(procurementBody(
                                farmerId, grossWeight, tareWeight, pricePerKg, paidAmount))))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        JsonNode node = objectMapper.readTree(response);
        return node.path("data").path("id").asLong();
    }

    private Map<String, Object> procurementBody(long farmerId, double grossWeight, double tareWeight,
                                                double pricePerKg, double paidAmount) {
        Map<String, Object> body = new HashMap<>();
        body.put("farmerId", farmerId);
        body.put("procurementDate", "2026-01-15");
        body.put("paddyVariety", "BPT 5204");
        body.put("grossWeight", grossWeight);
        body.put("tareWeight", tareWeight);
        body.put("pricePerKg", pricePerKg);
        body.put("paidAmount", paidAmount);
        body.put("vehicleNumber", "AP 16 AB 1234");
        return body;
    }
}
