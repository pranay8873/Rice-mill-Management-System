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
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * End-to-end test of the Inventory module over the real HTTP, service and persistence layers
 * against the isolated H2 test profile, including the milling-to-inventory integration.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
@WithMockUser(roles = "MANAGER")
class InventoryIntegrationTest {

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
    void ownershipTypeIsExposedInInventoryResponses() throws Exception {
        long millOwnedId = createItemWithOwnership("Head Rice", "HEAD_RICE", 10.0, 5000.0, 25.0, 100.0, "MILL_OWNED");
        long farmerOwnedId = createItemWithOwnership("Farmer Rice", "HEAD_RICE", 10.0, 5000.0, 25.0, 100.0, "FARMER_OWNED");

        mockMvc.perform(get("/api/v1/inventory/items/{id}", millOwnedId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.ownershipType").value("MILL_OWNED"));

        mockMvc.perform(get("/api/v1/inventory/items/{id}", farmerOwnedId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.ownershipType").value("FARMER_OWNED"));

        mockMvc.perform(get("/api/v1/inventory/items"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.length()").value(2));
    }

    @Test
    void millingOutputIsPostedToTheFourProductItems() throws Exception {
        long batchId = createMilledBatch();

        long headRice = createItem("Head Rice", "HEAD_RICE", 10.0, 5000.0, 25.0, null);
        long brokenRice = createItem("Broken Rice", "BROKEN_RICE", 10.0, 5000.0, 18.0, null);
        long bran = createItem("Rice Bran", "RICE_BRAN", 10.0, 5000.0, 8.0, null);
        long husk = createItem("Rice Husk", "RICE_HUSK", 10.0, 5000.0, 3.0, null);

        mockMvc.perform(post("/api/v1/inventory/milling-batches/{id}/post", batchId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.alreadyPosted").value(false))
                .andExpect(jsonPath("$.data.itemsPosted").value(4))
                .andExpect(jsonPath("$.data.transactions.length()").value(4))
                .andExpect(jsonPath("$.data.transactions[0].referenceType").value("MILLING"));

        mockMvc.perform(get("/api/v1/inventory/items/{id}/stock", headRice))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.currentStock").value(300.000))
                .andExpect(jsonPath("$.data.stockValue").value(7500.00));

        mockMvc.perform(get("/api/v1/inventory/items/{id}/stock", brokenRice))
                .andExpect(jsonPath("$.data.currentStock").value(75.000));

        mockMvc.perform(get("/api/v1/inventory/items/{id}/stock", bran))
                .andExpect(jsonPath("$.data.currentStock").value(50.000));

        mockMvc.perform(get("/api/v1/inventory/items/{id}/stock", husk))
                .andExpect(jsonPath("$.data.currentStock").value(50.000));

        mockMvc.perform(get("/api/v1/inventory/items/{id}/transactions", headRice))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.length()").value(1))
                .andExpect(jsonPath("$.data[0].transactionType").value("STOCK_IN"))
                .andExpect(jsonPath("$.data[0].referenceId").value(batchId))
                .andExpect(jsonPath("$.data[0].quantity").value(300.000));
    }

    @Test
    void postingTheSameBatchTwiceDoesNotDoubleStock() throws Exception {
        long batchId = createMilledBatch();
        long headRice = createItem("Head Rice", "HEAD_RICE", 10.0, 5000.0, 25.0, null);
        createItem("Broken Rice", "BROKEN_RICE", 10.0, 5000.0, 18.0, null);
        createItem("Rice Bran", "RICE_BRAN", 10.0, 5000.0, 8.0, null);
        createItem("Rice Husk", "RICE_HUSK", 10.0, 5000.0, 3.0, null);

        mockMvc.perform(post("/api/v1/inventory/milling-batches/{id}/post", batchId))
                .andExpect(status().isOk());

        mockMvc.perform(post("/api/v1/inventory/milling-batches/{id}/post", batchId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.message").value(
                        "Milling batch output was already posted to inventory"))
                .andExpect(jsonPath("$.data.alreadyPosted").value(true))
                .andExpect(jsonPath("$.data.itemsPosted").value(0));

        mockMvc.perform(get("/api/v1/inventory/items/{id}/stock", headRice))
                .andExpect(jsonPath("$.data.currentStock").value(300.000));

        mockMvc.perform(get("/api/v1/inventory/items/{id}/transactions", headRice))
                .andExpect(jsonPath("$.data.length()").value(1));
    }

    @Test
    void stockInStockOutAndAdjustmentStayInStepWithTheLedger() throws Exception {
        long itemId = createItem("Head Rice", "HEAD_RICE", 10.0, 5000.0, 25.0, 100.0);

        mockMvc.perform(post("/api/v1/inventory/items/{id}/stock-in", itemId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(stockOperation(50.0))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.previousStock").value(100.000))
                .andExpect(jsonPath("$.data.item.currentStock").value(150.000))
                .andExpect(jsonPath("$.data.transaction.totalCost").value(1250.00));

        mockMvc.perform(post("/api/v1/inventory/items/{id}/stock-out", itemId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(stockOperation(40.0))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.item.currentStock").value(110.000))
                .andExpect(jsonPath("$.data.transaction.transactionType").value("STOCK_OUT"));

        Map<String, Object> adjustment = Map.of(
                "newQuantity", 90.0,
                "reason", "Physical count");
        mockMvc.perform(post("/api/v1/inventory/items/{id}/adjust", itemId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(adjustment)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.item.currentStock").value(90.000))
                .andExpect(jsonPath("$.data.transaction.transactionType").value("ADJUSTMENT"))
                .andExpect(jsonPath("$.data.transaction.quantity").value(20.000));

        // Opening stock, stock-in, stock-out and adjustment.
        mockMvc.perform(get("/api/v1/inventory/items/{id}/transactions", itemId))
                .andExpect(jsonPath("$.data.length()").value(4))
                .andExpect(jsonPath("$.data[0].transactionType").value("ADJUSTMENT"));
    }

    @Test
    void stockOutBeyondAvailableStockIsRejected() throws Exception {
        long itemId = createItem("Head Rice", "HEAD_RICE", 10.0, 5000.0, 25.0, 100.0);

        mockMvc.perform(post("/api/v1/inventory/items/{id}/stock-out", itemId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(stockOperation(150.0))))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message").value(
                        "Insufficient stock for item 'ITM000001': available 100.000, requested 150.000"));

        mockMvc.perform(get("/api/v1/inventory/items/{id}/stock", itemId))
                .andExpect(jsonPath("$.data.currentStock").value(100.000));
    }

    @Test
    void deactivatedItemsRefuseFurtherStockOperations() throws Exception {
        long itemId = createItem("Head Rice", "HEAD_RICE", 10.0, 5000.0, 25.0, 100.0);

        mockMvc.perform(patch("/api/v1/inventory/items/{id}/deactivate", itemId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.active").value(false));

        mockMvc.perform(post("/api/v1/inventory/items/{id}/stock-in", itemId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(stockOperation(10.0))))
                .andExpect(status().isNotFound());

        mockMvc.perform(get("/api/v1/inventory/items/{id}", itemId))
                .andExpect(status().isNotFound());

        mockMvc.perform(get("/api/v1/inventory/items"))
                .andExpect(jsonPath("$.data.length()").value(0));
    }

    @Test
    void duplicateItemCodesAreRejected() throws Exception {
        createItem("Head Rice", "HEAD_RICE", 10.0, 5000.0, 25.0, null);

        mockMvc.perform(post("/api/v1/inventory/items")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(
                                itemBody("Broken Rice", "BROKEN_RICE", 10.0, 5000.0, 18.0, null,
                                        "itm000001"))))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message").value(
                        "An inventory item with code 'ITM000001' already exists"));
    }

    @Test
    void lowStockSearchAndCategoryQueriesReportTheRightItems() throws Exception {
        createItem("Head Rice", "HEAD_RICE", 10.0, 5000.0, 25.0, 500.0);
        createItem("Gunny Bag 50kg", "GUNNY_BAGS", 100.0, 5000.0, 12.0, 0.0);
        createItem("Broken Rice", "BROKEN_RICE", 10.0, 5000.0, 18.0, 500.0);

        mockMvc.perform(get("/api/v1/inventory/items/low-stock"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.length()").value(1))
                .andExpect(jsonPath("$.data[0].category").value("GUNNY_BAGS"));

        mockMvc.perform(get("/api/v1/inventory/items/search").param("name", "rice"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.length()").value(2));

        mockMvc.perform(get("/api/v1/inventory/items/category/GUNNY_BAGS"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.length()").value(1))
                .andExpect(jsonPath("$.data[0].unitOfMeasurement").value("BAG"));
    }

    @Test
    void itemMasterDataCanBeUpdatedWithoutTouchingStock() throws Exception {
        long itemId = createItem("Head Rice", "HEAD_RICE", 10.0, 5000.0, 25.0, 100.0);

        mockMvc.perform(put("/api/v1/inventory/items/{id}", itemId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(
                                itemBody("Premium Head Rice", "HEAD_RICE", 20.0, 8000.0, 30.0,
                                        5000.0, null))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.itemName").value("Premium Head Rice"))
                .andExpect(jsonPath("$.data.unitCost").value(30.00))
                // The opening stock sent in the body is ignored by an update.
                .andExpect(jsonPath("$.data.currentStock").value(100.000))
                .andExpect(jsonPath("$.data.stockValue").value(3000.00));
    }

    // --- helpers ---------------------------------------------------------------------------

    private long createFarmer(String fullName, String phoneNumber) throws Exception {
        Map<String, Object> body = Map.of(
                "fullName", fullName,
                "phoneNumber", phoneNumber,
                "village", "Kothapalli",
                "district", "Rajanna Sircilla",
                "state", "Telangana");
        return idOf(mockMvc.perform(post("/api/v1/farmers")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(body)))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString());
    }

    private long createProcurement(long farmerId) throws Exception {
        Map<String, Object> body = new HashMap<>();
        body.put("farmerId", farmerId);
        body.put("procurementDate", "2026-01-15");
        body.put("paddyVariety", "BPT 5204");
        body.put("grossWeight", 1000.0);
        body.put("tareWeight", 200.0);
        body.put("pricePerKg", 20.0);
        body.put("paidAmount", 0.0);
        return idOf(mockMvc.perform(post("/api/v1/procurements")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(body)))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString());
    }

    /** Mills 500 kg of procured paddy into 300 kg head rice, 75 broken, 50 bran and 50 husk. */
    private long createMilledBatch() throws Exception {
        long farmerId = createFarmer("Ravi Kumar", "9876543210");
        long procurementId = createProcurement(farmerId);

        Map<String, Object> body = new HashMap<>();
        body.put("farmerId", farmerId);
        body.put("procurementId", procurementId);
        body.put("millingType", "DIRECT_PROCUREMENT");
        body.put("millingDate", "2026-02-10");
        body.put("paddyVariety", "BPT 5204");
        body.put("inputPaddyWeight", 500.0);
        body.put("headRiceWeight", 300.0);
        body.put("brokenRiceWeight", 75.0);
        body.put("branWeight", 50.0);
        body.put("huskWeight", 50.0);
        body.put("millingChargePerKg", 2.0);
        body.put("paidAmount", 200.0);

        return idOf(mockMvc.perform(post("/api/v1/milling-batches")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(body)))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString());
    }

    private long createItemWithOwnership(String name, String category, double minimum, double maximum,
                                        double unitCost, Double openingStock, String ownershipType) throws Exception {
        Map<String, Object> body = new HashMap<>();
        body.put("itemName", name);
        body.put("category", category);
        body.put("unitOfMeasurement", "GUNNY_BAGS".equals(category) ? "BAG" : "KG");
        body.put("minimumStockLevel", minimum);
        body.put("maximumStockLevel", maximum);
        body.put("unitCost", unitCost);
        if (openingStock != null) {
            body.put("openingStock", openingStock);
        }
        body.put("ownershipType", ownershipType);
        String response = mockMvc.perform(post("/api/v1/inventory/items")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(body)))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        return idOf(response);
    }

    private long createItem(String name, String category, double minimum, double maximum,
                            double unitCost, Double openingStock) throws Exception {
        String response = mockMvc.perform(post("/api/v1/inventory/items")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(
                                itemBody(name, category, minimum, maximum, unitCost, openingStock, null))))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        return idOf(response);
    }

    private Map<String, Object> itemBody(String name, String category, double minimum,
                                         double maximum, double unitCost, Double openingStock,
                                         String itemCode) {
        Map<String, Object> body = new HashMap<>();
        if (itemCode != null) {
            body.put("itemCode", itemCode);
        }
        body.put("itemName", name);
        body.put("category", category);
        // Bags are counted in bags; every other fixture item is a weight.
        body.put("unitOfMeasurement", "GUNNY_BAGS".equals(category) ? "BAG" : "KG");
        body.put("minimumStockLevel", minimum);
        body.put("maximumStockLevel", maximum);
        body.put("unitCost", unitCost);
        if (openingStock != null) {
            body.put("openingStock", openingStock);
        }
        return body;
    }

    private Map<String, Object> stockOperation(double quantity) {
        Map<String, Object> body = new HashMap<>();
        body.put("quantity", quantity);
        body.put("notes", "Warehouse movement");
        return body;
    }

    private long idOf(String response) throws Exception {
        return objectMapper.readTree(response).path("data").path("id").asLong();
    }
}
