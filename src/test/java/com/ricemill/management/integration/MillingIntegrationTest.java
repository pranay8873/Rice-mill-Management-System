package com.ricemill.management.integration;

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
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * End-to-end test of the Milling workflow over the real HTTP, service and persistence layers
 * against the isolated H2 test profile. It covers both milling types, ownership separation, the
 * remaining-weight limit and farmer-level aggregation.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
@WithMockUser(roles = "MANAGER")
class MillingIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private com.ricemill.management.accounting.repository.AccountRepository accountRepository;

    @org.junit.jupiter.api.BeforeEach
    void setupAccounts() {
        createAccount("CASH-001", "Cash", com.ricemill.management.accounting.enums.AccountType.ASSET);
        createAccount("BANK-001", "Bank", com.ricemill.management.accounting.enums.AccountType.ASSET);
        createAccount("AP-001", "Accounts Payable", com.ricemill.management.accounting.enums.AccountType.LIABILITY);
        createAccount("INV-001", "Inventory", com.ricemill.management.accounting.enums.AccountType.ASSET);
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
    void directProcurementMillingProducesMillOwnedOutput() throws Exception {
        long farmerId = createFarmer("Ravi Kumar", "9876543210");
        long procurementId = createProcurement(farmerId, 1000.0, 200.0);

        mockMvc.perform(post("/api/v1/milling-batches")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(
                                millingBody(farmerId, procurementId, "DIRECT_PROCUREMENT",
                                        500.0, 300.0, 75.0, 50.0, 50.0, 2.0, 200.0))))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.batchCode").value("MILL-2026-0001"))
                .andExpect(jsonPath("$.data.millingType").value("DIRECT_PROCUREMENT"))
                .andExpect(jsonPath("$.data.ownershipType").value("MILL_OWNED"))
                .andExpect(jsonPath("$.data.procurementId").value(procurementId))
                .andExpect(jsonPath("$.data.procurementCode").value("PROC-2026-0001"))
                .andExpect(jsonPath("$.data.totalOutputWeight").value(475.000))
                .andExpect(jsonPath("$.data.processingLossWeight").value(25.000))
                .andExpect(jsonPath("$.data.totalMillingCharge").value(1000.00))
                .andExpect(jsonPath("$.data.balanceAmount").value(800.00))
                .andExpect(jsonPath("$.data.paymentStatus").value("PARTIALLY_PAID"));
    }

    @Test
    void customMillingProducesFarmerOwnedOutputAndChargesFee() throws Exception {
        long farmerId = createFarmer("Ravi Kumar", "9876543210");

        mockMvc.perform(post("/api/v1/milling-batches")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(
                                millingBody(farmerId, null, "CUSTOM_MILLING",
                                        400.0, 240.0, 60.0, 40.0, 40.0, 1.5, 600.0))))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.millingType").value("CUSTOM_MILLING"))
                .andExpect(jsonPath("$.data.ownershipType").value("FARMER_OWNED"))
                .andExpect(jsonPath("$.data.procurementId").doesNotExist())
                .andExpect(jsonPath("$.data.totalOutputWeight").value(380.000))
                .andExpect(jsonPath("$.data.processingLossWeight").value(20.000))
                .andExpect(jsonPath("$.data.totalMillingCharge").value(600.00))
                .andExpect(jsonPath("$.data.balanceAmount").value(0.00))
                .andExpect(jsonPath("$.data.paymentStatus").value("PAID"));
    }

    @Test
    void procurementCannotBeProcessedBeyondRemainingWeight() throws Exception {
        long farmerId = createFarmer("Ravi Kumar", "9876543210");
        long procurementId = createProcurement(farmerId, 1000.0, 200.0);

        createMillingBatch(farmerId, procurementId, "DIRECT_PROCUREMENT",
                500.0, 300.0, 75.0, 50.0, 50.0, 0.0, 0.0);

        // Procurement net weight is 800 kg and 500 kg are already processed: 400 kg would exceed.
        mockMvc.perform(post("/api/v1/milling-batches")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(
                                millingBody(farmerId, procurementId, "DIRECT_PROCUREMENT",
                                        400.0, 240.0, 60.0, 40.0, 40.0, 0.0, 0.0))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value(
                        "Input paddy weight (400.000) exceeds remaining procurement weight (300.000)"));
    }

    @Test
    void fullyProcessedProcurementIsRejected() throws Exception {
        long farmerId = createFarmer("Ravi Kumar", "9876543210");
        long procurementId = createProcurement(farmerId, 1000.0, 200.0);

        createMillingBatch(farmerId, procurementId, "DIRECT_PROCUREMENT",
                800.0, 480.0, 120.0, 80.0, 80.0, 0.0, 0.0);

        mockMvc.perform(post("/api/v1/milling-batches")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(
                                millingBody(farmerId, procurementId, "DIRECT_PROCUREMENT",
                                        1.0, 0.6, 0.2, 0.1, 0.05, 0.0, 0.0))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").exists());
    }

    @Test
    void customMillingMustNotReferenceProcurement() throws Exception {
        long farmerId = createFarmer("Ravi Kumar", "9876543210");
        long procurementId = createProcurement(farmerId, 1000.0, 200.0);

        mockMvc.perform(post("/api/v1/milling-batches")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(
                                millingBody(farmerId, procurementId, "CUSTOM_MILLING",
                                        100.0, 60.0, 20.0, 10.0, 5.0, 1.0, 0.0))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value(
                        "Procurement id must not be provided for custom milling"));
    }

    @Test
    void outputWeightExceedingInputIsRejected() throws Exception {
        long farmerId = createFarmer("Ravi Kumar", "9876543210");

        mockMvc.perform(post("/api/v1/milling-batches")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(
                                millingBody(farmerId, null, "CUSTOM_MILLING",
                                        100.0, 80.0, 20.0, 10.0, 5.0, 1.0, 0.0))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").exists());
    }

    @Test
    void farmerMillingSummaryAggregatesBothMillingTypes() throws Exception {
        long farmerId = createFarmer("Ravi Kumar", "9876543210");
        long procurementId = createProcurement(farmerId, 1000.0, 200.0);

        createMillingBatch(farmerId, procurementId, "DIRECT_PROCUREMENT",
                500.0, 300.0, 75.0, 50.0, 50.0, 2.0, 200.0);
        createMillingBatch(farmerId, null, "CUSTOM_MILLING",
                200.0, 120.0, 30.0, 20.0, 20.0, 1.5, 300.0);

        mockMvc.perform(get("/api/v1/milling-batches/farmer/{farmerId}/summary", farmerId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.farmerId").value(farmerId))
                .andExpect(jsonPath("$.data.totalBatchCount").value(2))
                .andExpect(jsonPath("$.data.totalInputPaddyWeight").value(700.000))
                .andExpect(jsonPath("$.data.totalOutputWeight").value(665.000))
                .andExpect(jsonPath("$.data.totalMillingCharge").value(1300.00))
                .andExpect(jsonPath("$.data.totalPaidAmount").value(500.00))
                .andExpect(jsonPath("$.data.totalBalanceAmount").value(800.00));
    }

    @Test
    void batchQueriesAndSoftDeleteWork() throws Exception {
        long farmerId = createFarmer("Ravi Kumar", "9876543210");
        long procurementId = createProcurement(farmerId, 1000.0, 200.0);
        long batchId = createMillingBatch(farmerId, procurementId, "DIRECT_PROCUREMENT",
                500.0, 300.0, 75.0, 50.0, 50.0, 0.0, 0.0);

        mockMvc.perform(get("/api/v1/milling-batches/farmer/{farmerId}", farmerId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.length()").value(1));

        mockMvc.perform(get("/api/v1/milling-batches/procurement/{procurementId}", procurementId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.length()").value(1));

        mockMvc.perform(get("/api/v1/milling-batches/date-range")
                        .param("startDate", "2026-02-01")
                        .param("endDate", "2026-02-28"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.length()").value(1));

        mockMvc.perform(get("/api/v1/milling-batches/search").param("farmerName", "Ravi"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.length()").value(1));

        mockMvc.perform(patch("/api/v1/milling-batches/{id}/deactivate", batchId))
                .andExpect(status().isOk());

        mockMvc.perform(get("/api/v1/milling-batches/{id}", batchId))
                .andExpect(status().isNotFound());

        mockMvc.perform(get("/api/v1/milling-batches"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.length()").value(0));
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

    private long createProcurement(long farmerId, double grossWeight, double tareWeight) throws Exception {
        Map<String, Object> body = new HashMap<>();
        body.put("farmerId", farmerId);
        body.put("procurementDate", "2026-01-15");
        body.put("paddyVariety", "BPT 5204");
        body.put("grossWeight", grossWeight);
        body.put("tareWeight", tareWeight);
        body.put("pricePerKg", 20.0);
        body.put("paidAmount", 0.0);
        String response = mockMvc.perform(post("/api/v1/procurements")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(body)))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        return objectMapper.readTree(response).path("data").path("id").asLong();
    }

    private long createMillingBatch(long farmerId, Long procurementId, String millingType,
                                    double input, double headRice, double brokenRice,
                                    double bran, double husk, double chargePerKg,
                                    double paidAmount) throws Exception {
        String response = mockMvc.perform(post("/api/v1/milling-batches")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(millingBody(
                                farmerId, procurementId, millingType, input, headRice, brokenRice,
                                bran, husk, chargePerKg, paidAmount))))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        return objectMapper.readTree(response).path("data").path("id").asLong();
    }

    private Map<String, Object> millingBody(long farmerId, Long procurementId, String millingType,
                                            double input, double headRice, double brokenRice,
                                            double bran, double husk, double chargePerKg,
                                            double paidAmount) {
        Map<String, Object> body = new HashMap<>();
        body.put("farmerId", farmerId);
        body.put("procurementId", procurementId);
        body.put("millingType", millingType);
        body.put("millingDate", "2026-02-10");
        body.put("paddyVariety", "BPT 5204");
        body.put("inputPaddyWeight", input);
        body.put("headRiceWeight", headRice);
        body.put("brokenRiceWeight", brokenRice);
        body.put("branWeight", bran);
        body.put("huskWeight", husk);
        body.put("millingChargePerKg", chargePerKg);
        body.put("paidAmount", paidAmount);
        body.put("notes", "Morning shift");
        return body;
    }
}
