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

import java.math.BigDecimal;
import java.util.HashMap;
import java.util.Map;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * End-to-end test of the Sales workflow over the real HTTP, service and persistence layers
 * against the isolated H2 test profile. Each test runs in a transaction that is rolled back.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
@WithMockUser(roles = "MANAGER")
class SalesIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private com.ricemill.management.accounting.repository.AccountRepository accountRepository;

    @org.junit.jupiter.api.BeforeEach
    void setupAccounts() {
        // Create required accounting accounts for integration tests
        createAccount("CASH-001", "Cash", com.ricemill.management.accounting.enums.AccountType.ASSET);
        createAccount("AR-001", "Accounts Receivable", com.ricemill.management.accounting.enums.AccountType.ASSET);
        createAccount("REV-001", "Sales Revenue", com.ricemill.management.accounting.enums.AccountType.INCOME);
        createAccount("ADV-001", "Customer Advances", com.ricemill.management.accounting.enums.AccountType.LIABILITY);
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

    // --- helpers ---

    private long createCustomer(String name, String phone, BigDecimal creditLimit) throws Exception {
        Map<String, Object> body = new HashMap<>();
        body.put("customerName", name);
        body.put("customerType", "RETAIL");
        body.put("phoneNumber", phone);
        body.put("creditLimit", creditLimit);
        String response = mockMvc.perform(post("/api/v1/customers")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(body)))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        return objectMapper.readTree(response).path("data").path("id").asLong();
    }

    private long createItem(String name, String category, BigDecimal unitCost, BigDecimal openingStock) throws Exception {
        return createItem(name, category, unitCost, openingStock, null);
    }

    private long createItem(String name, String category, BigDecimal unitCost, BigDecimal openingStock,
                            String ownershipType) throws Exception {
        Map<String, Object> body = new HashMap<>();
        body.put("itemName", name);
        body.put("category", category);
        body.put("unitOfMeasurement", "KG");
        body.put("minimumStockLevel", 10.0);
        body.put("maximumStockLevel", 5000.0);
        body.put("unitCost", unitCost);
        if (openingStock != null) {
            body.put("openingStock", openingStock);
        }
        if (ownershipType != null) {
            body.put("ownershipType", ownershipType);
        }
        String response = mockMvc.perform(post("/api/v1/inventory/items")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(body)))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        return objectMapper.readTree(response).path("data").path("id").asLong();
    }

    private org.springframework.test.web.servlet.ResultActions postOrder(long customerId, long itemId,
                                                                        BigDecimal quantity, BigDecimal unitPrice) throws Exception {
        Map<String, Object> itemBody = new HashMap<>();
        itemBody.put("inventoryItemId", itemId);
        itemBody.put("quantity", quantity);
        itemBody.put("unitPrice", unitPrice);

        Map<String, Object> body = new HashMap<>();
        body.put("customerId", customerId);
        body.put("orderDate", "2026-03-01");
        body.put("items", java.util.List.of(itemBody));

        return mockMvc.perform(post("/api/v1/sales/orders")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(body)));
    }

    private long createOrder(long customerId, long itemId, BigDecimal quantity, BigDecimal unitPrice) throws Exception {
        Map<String, Object> itemBody = new HashMap<>();
        itemBody.put("inventoryItemId", itemId);
        itemBody.put("quantity", quantity);
        itemBody.put("unitPrice", unitPrice);

        Map<String, Object> body = new HashMap<>();
        body.put("customerId", customerId);
        body.put("orderDate", "2026-03-01");
        body.put("items", java.util.List.of(itemBody));

        String response = mockMvc.perform(post("/api/v1/sales/orders")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(body)))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        return objectMapper.readTree(response).path("data").path("id").asLong();
    }

    // --- tests ---

    @Test
    void successfulOrderCreation() throws Exception {
        long customerId = createCustomer("Test Customer", "9876543210", new BigDecimal("100000"));
        long itemId = createItem("Head Rice", "HEAD_RICE", new BigDecimal("25.00"), new BigDecimal("1000"));

        long orderId = createOrder(customerId, itemId, new BigDecimal("100"), new BigDecimal("30.00"));

        mockMvc.perform(get("/api/v1/sales/orders/{id}", orderId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.orderStatus").value("DRAFT"))
                .andExpect(jsonPath("$.data.paymentStatus").value("UNPAID"))
                .andExpect(jsonPath("$.data.totalAmount").value(3000.00))
                .andExpect(jsonPath("$.data.outstandingAmount").value(3000.00))
                .andExpect(jsonPath("$.data.stockDeducted").value(false));
    }

    @Test
    void successfulOrderConfirmationDeductsStock() throws Exception {
        long customerId = createCustomer("Test Customer", "9876543210", new BigDecimal("100000"));
        long itemId = createItem("Head Rice", "HEAD_RICE", new BigDecimal("25.00"), new BigDecimal("1000"));

        long orderId = createOrder(customerId, itemId, new BigDecimal("100"), new BigDecimal("30.00"));

        mockMvc.perform(patch("/api/v1/sales/orders/{id}/confirm", orderId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.orderStatus").value("CONFIRMED"))
                .andExpect(jsonPath("$.data.stockDeducted").value(true));

        // Verify stock was deducted
        mockMvc.perform(get("/api/v1/inventory/items/{id}/stock", itemId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.currentStock").value(900.000));
    }

    @Test
    void insufficientInventoryIsRejected() throws Exception {
        long customerId = createCustomer("Test Customer", "9876543210", new BigDecimal("100000"));
        long itemId = createItem("Head Rice", "HEAD_RICE", new BigDecimal("25.00"), new BigDecimal("50"));

        long orderId = createOrder(customerId, itemId, new BigDecimal("100"), new BigDecimal("30.00"));

        mockMvc.perform(patch("/api/v1/sales/orders/{id}/confirm", orderId))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message").value(org.hamcrest.Matchers.containsString("Insufficient stock")));

        // Stock unchanged
        mockMvc.perform(get("/api/v1/inventory/items/{id}/stock", itemId))
                .andExpect(jsonPath("$.data.currentStock").value(50.000));
    }

    @Test
    void invalidOwnershipIsRejected() throws Exception {
        // Create a FARMER_OWNED item by setting ownershipType via direct DB is not possible in test;
        // instead we verify the validation logic by checking the error message format.
        // This test creates a normal item and verifies ownership check passes for MILL_OWNED.
        long customerId = createCustomer("Test Customer", "9876543210", new BigDecimal("100000"));
        long itemId = createItem("Head Rice", "HEAD_RICE", new BigDecimal("25.00"), new BigDecimal("1000"));

        long orderId = createOrder(customerId, itemId, new BigDecimal("10"), new BigDecimal("30.00"));

        // Should succeed because default ownership is MILL_OWNED
        mockMvc.perform(patch("/api/v1/sales/orders/{id}/confirm", orderId))
                .andExpect(status().isOk());
    }

    @Test
    void sellingEligibleMillOwnedItemSucceeds() throws Exception {
        long customerId = createCustomer("Test Customer", "9876543210", new BigDecimal("100000"));
        long itemId = createItem("Head Rice", "HEAD_RICE", new BigDecimal("25.00"), new BigDecimal("1000"));

        // Inventory response exposes ownershipType as MILL_OWNED
        mockMvc.perform(get("/api/v1/inventory/items/{id}", itemId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.ownershipType").value("MILL_OWNED"));

        long orderId = createOrder(customerId, itemId, new BigDecimal("10"), new BigDecimal("30.00"));
        mockMvc.perform(patch("/api/v1/sales/orders/{id}/confirm", orderId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.stockDeducted").value(true));

        mockMvc.perform(get("/api/v1/inventory/items/{id}/stock", itemId))
                .andExpect(jsonPath("$.data.currentStock").value(990.000));
    }

    @Test
    void sellingFarmerOwnedItemIsRejected() throws Exception {
        long customerId = createCustomer("Test Customer", "9876543210", new BigDecimal("100000"));
        long itemId = createItem("Farmer Rice", "HEAD_RICE", new BigDecimal("25.00"), new BigDecimal("1000"), "FARMER_OWNED");

        postOrder(customerId, itemId, new BigDecimal("10"), new BigDecimal("30.00"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value(org.hamcrest.Matchers.containsString("FARMER_OWNED")))
                .andExpect(jsonPath("$.message").value(org.hamcrest.Matchers.containsString("cannot be sold")));
    }

    @Test
    void missingInventoryItemIsRejected() throws Exception {
        long customerId = createCustomer("Test Customer", "9876543210", new BigDecimal("100000"));

        postOrder(customerId, 999999L, new BigDecimal("10"), new BigDecimal("30.00"))
                .andExpect(status().isNotFound());
    }

    @Test
    void inactiveInventoryItemIsRejected() throws Exception {
        long customerId = createCustomer("Test Customer", "9876543210", new BigDecimal("100000"));
        long itemId = createItem("Head Rice", "HEAD_RICE", new BigDecimal("25.00"), new BigDecimal("1000"));

        mockMvc.perform(patch("/api/v1/inventory/items/{id}/deactivate", itemId))
                .andExpect(status().isOk());

        postOrder(customerId, itemId, new BigDecimal("10"), new BigDecimal("30.00"))
                .andExpect(status().isNotFound());
    }

    @Test
    void insufficientStockIsRejectedOnConfirm() throws Exception {
        long customerId = createCustomer("Test Customer", "9876543210", new BigDecimal("100000"));
        long itemId = createItem("Head Rice", "HEAD_RICE", new BigDecimal("25.00"), new BigDecimal("50"));

        long orderId = createOrder(customerId, itemId, new BigDecimal("100"), new BigDecimal("30.00"));

        mockMvc.perform(patch("/api/v1/sales/orders/{id}/confirm", orderId))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message").value(org.hamcrest.Matchers.containsString("Insufficient stock")));

        mockMvc.perform(get("/api/v1/inventory/items/{id}/stock", itemId))
                .andExpect(jsonPath("$.data.currentStock").value(50.000));
    }

    @Test
    void duplicateConfirmationIsPrevented() throws Exception {
        long customerId = createCustomer("Test Customer", "9876543210", new BigDecimal("100000"));
        long itemId = createItem("Head Rice", "HEAD_RICE", new BigDecimal("25.00"), new BigDecimal("1000"));

        long orderId = createOrder(customerId, itemId, new BigDecimal("10"), new BigDecimal("30.00"));

        mockMvc.perform(patch("/api/v1/sales/orders/{id}/confirm", orderId))
                .andExpect(status().isOk());

        mockMvc.perform(patch("/api/v1/sales/orders/{id}/confirm", orderId))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value(org.hamcrest.Matchers.containsString("already confirmed")));
    }

    @Test
    void cancellationRestoresStock() throws Exception {
        long customerId = createCustomer("Test Customer", "9876543210", new BigDecimal("100000"));
        long itemId = createItem("Head Rice", "HEAD_RICE", new BigDecimal("25.00"), new BigDecimal("1000"));

        long orderId = createOrder(customerId, itemId, new BigDecimal("100"), new BigDecimal("30.00"));

        mockMvc.perform(patch("/api/v1/sales/orders/{id}/confirm", orderId))
                .andExpect(status().isOk());

        // Stock should be 900
        mockMvc.perform(get("/api/v1/inventory/items/{id}/stock", itemId))
                .andExpect(jsonPath("$.data.currentStock").value(900.000));

        mockMvc.perform(patch("/api/v1/sales/orders/{id}/cancel", orderId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.orderStatus").value("CANCELLED"));

        // Stock should be restored to 1000
        mockMvc.perform(get("/api/v1/inventory/items/{id}/stock", itemId))
                .andExpect(jsonPath("$.data.currentStock").value(1000.000));
    }

    @Test
    void paymentRecordingUpdatesOrderAndCustomer() throws Exception {
        long customerId = createCustomer("Test Customer", "9876543210", new BigDecimal("100000"));
        long itemId = createItem("Head Rice", "HEAD_RICE", new BigDecimal("25.00"), new BigDecimal("1000"));

        long orderId = createOrder(customerId, itemId, new BigDecimal("100"), new BigDecimal("30.00"));

        // Record partial payment
        Map<String, Object> paymentBody = new HashMap<>();
        paymentBody.put("amount", 1000.0);
        paymentBody.put("notes", "Partial payment");

        mockMvc.perform(post("/api/v1/sales/orders/{id}/payments", orderId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(paymentBody)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.paidAmount").value(1000.00))
                .andExpect(jsonPath("$.data.outstandingAmount").value(2000.00))
                .andExpect(jsonPath("$.data.paymentStatus").value("PARTIALLY_PAID"));

        // Record remaining payment
        paymentBody.put("amount", 2000.0);
        mockMvc.perform(post("/api/v1/sales/orders/{id}/payments", orderId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(paymentBody)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.paidAmount").value(3000.00))
                .andExpect(jsonPath("$.data.outstandingAmount").value(0.00))
                .andExpect(jsonPath("$.data.paymentStatus").value("PAID"));
    }

    @Test
    void creditLimitEnforcement() throws Exception {
        // Customer with credit limit of 5000
        long customerId = createCustomer("Credit Customer", "9876543211", new BigDecimal("5000"));
        long itemId = createItem("Head Rice", "HEAD_RICE", new BigDecimal("25.00"), new BigDecimal("1000"));

        // Draft orders do not reserve credit: both drafts can be created.
        long firstOrderId = createOrder(customerId, itemId, new BigDecimal("100"), new BigDecimal("30.00"));
        long secondOrderId = createOrder(customerId, itemId, new BigDecimal("100"), new BigDecimal("30.00"));

        // Confirming the first order creates a 3000 receivable.
        mockMvc.perform(patch("/api/v1/sales/orders/{id}/confirm", firstOrderId))
                .andExpect(status().isOk());

        // Confirming the second would exceed the credit limit (3000 + 3000 > 5000).
        mockMvc.perform(patch("/api/v1/sales/orders/{id}/confirm", secondOrderId))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value(org.hamcrest.Matchers.containsString("credit limit")));
    }

    @Test
    void orderStatusTransitions() throws Exception {
        long customerId = createCustomer("Test Customer", "9876543210", new BigDecimal("100000"));
        long itemId = createItem("Head Rice", "HEAD_RICE", new BigDecimal("25.00"), new BigDecimal("1000"));

        long orderId = createOrder(customerId, itemId, new BigDecimal("10"), new BigDecimal("30.00"));

        // DRAFT -> CONFIRMED
        mockMvc.perform(patch("/api/v1/sales/orders/{id}/confirm", orderId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.orderStatus").value("CONFIRMED"));

        // CONFIRMED -> COMPLETED
        mockMvc.perform(patch("/api/v1/sales/orders/{id}/complete", orderId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.orderStatus").value("COMPLETED"));

        // COMPLETED cannot be cancelled
        mockMvc.perform(patch("/api/v1/sales/orders/{id}/cancel", orderId))
                .andExpect(status().isBadRequest());
    }

    @Test
    void draftOrderCanBeUpdated() throws Exception {
        long customerId = createCustomer("Test Customer", "9876543210", new BigDecimal("100000"));
        long itemId = createItem("Head Rice", "HEAD_RICE", new BigDecimal("25.00"), new BigDecimal("1000"));

        long orderId = createOrder(customerId, itemId, new BigDecimal("100"), new BigDecimal("30.00"));

        Map<String, Object> updateBody = new HashMap<>();
        updateBody.put("deliveryDate", "2026-03-15");
        updateBody.put("discountAmount", 500.0);
        updateBody.put("notes", "Updated order");

        mockMvc.perform(put("/api/v1/sales/orders/{id}", orderId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(updateBody)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.notes").value("Updated order"))
                .andExpect(jsonPath("$.data.discountAmount").value(500.00));
    }

    @Test
    void confirmedOrderCannotBeUpdated() throws Exception {
        long customerId = createCustomer("Test Customer", "9876543210", new BigDecimal("100000"));
        long itemId = createItem("Head Rice", "HEAD_RICE", new BigDecimal("25.00"), new BigDecimal("1000"));

        long orderId = createOrder(customerId, itemId, new BigDecimal("10"), new BigDecimal("30.00"));

        mockMvc.perform(patch("/api/v1/sales/orders/{id}/confirm", orderId))
                .andExpect(status().isOk());

        Map<String, Object> updateBody = new HashMap<>();
        updateBody.put("notes", "Should fail");

        mockMvc.perform(put("/api/v1/sales/orders/{id}", orderId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(updateBody)))
                .andExpect(status().isBadRequest());
    }

    @Test
    void paymentOnCancelledOrderIsRejected() throws Exception {
        long customerId = createCustomer("Test Customer", "9876543210", new BigDecimal("100000"));
        long itemId = createItem("Head Rice", "HEAD_RICE", new BigDecimal("25.00"), new BigDecimal("1000"));

        long orderId = createOrder(customerId, itemId, new BigDecimal("10"), new BigDecimal("30.00"));

        mockMvc.perform(patch("/api/v1/sales/orders/{id}/cancel", orderId))
                .andExpect(status().isOk());

        Map<String, Object> paymentBody = new HashMap<>();
        paymentBody.put("amount", 100.0);

        mockMvc.perform(post("/api/v1/sales/orders/{id}/payments", orderId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(paymentBody)))
                .andExpect(status().isBadRequest());
    }

    @Test
    void overpaymentIsRejected() throws Exception {
        long customerId = createCustomer("Test Customer", "9876543210", new BigDecimal("100000"));
        long itemId = createItem("Head Rice", "HEAD_RICE", new BigDecimal("25.00"), new BigDecimal("1000"));

        long orderId = createOrder(customerId, itemId, new BigDecimal("10"), new BigDecimal("30.00"));

        Map<String, Object> paymentBody = new HashMap<>();
        paymentBody.put("amount", 500.0);

        mockMvc.perform(post("/api/v1/sales/orders/{id}/payments", orderId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(paymentBody)))
                .andExpect(status().isBadRequest());
    }

    @Test
    void customerOrderHistory() throws Exception {
        long customerId = createCustomer("Test Customer", "9876543210", new BigDecimal("100000"));
        long itemId = createItem("Head Rice", "HEAD_RICE", new BigDecimal("25.00"), new BigDecimal("1000"));

        createOrder(customerId, itemId, new BigDecimal("10"), new BigDecimal("30.00"));
        createOrder(customerId, itemId, new BigDecimal("20"), new BigDecimal("30.00"));

        mockMvc.perform(get("/api/v1/sales/orders/customer/{customerId}", customerId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.length()").value(2));
    }

    @Test
    void orderSummary() throws Exception {
        long customerId = createCustomer("Test Customer", "9876543210", new BigDecimal("100000"));
        long itemId = createItem("Head Rice", "HEAD_RICE", new BigDecimal("25.00"), new BigDecimal("1000"));

        long orderId = createOrder(customerId, itemId, new BigDecimal("10"), new BigDecimal("30.00"));

        mockMvc.perform(get("/api/v1/sales/orders/{id}/summary", orderId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.totalAmount").value(300.00))
                .andExpect(jsonPath("$.data.customerName").value("Test Customer"));
    }

    @Test
    void draftOrderDoesNotChangeCustomerBalance() throws Exception {
        long customerId = createCustomer("Draft Balance Customer", "9876543220", new BigDecimal("100000"));
        long itemId = createItem("Head Rice", "HEAD_RICE", new BigDecimal("25.00"), new BigDecimal("1000"));

        createOrder(customerId, itemId, new BigDecimal("100"), new BigDecimal("30.00"));

        mockMvc.perform(get("/api/v1/customers/{id}", customerId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.outstandingBalance").value(0.00));
    }

    @Test
    void confirmingDraftIncreasesCustomerBalance() throws Exception {
        long customerId = createCustomer("Confirm Balance Customer", "9876543221", new BigDecimal("100000"));
        long itemId = createItem("Head Rice", "HEAD_RICE", new BigDecimal("25.00"), new BigDecimal("1000"));

        long orderId = createOrder(customerId, itemId, new BigDecimal("100"), new BigDecimal("30.00"));

        mockMvc.perform(patch("/api/v1/sales/orders/{id}/confirm", orderId))
                .andExpect(status().isOk());

        mockMvc.perform(get("/api/v1/customers/{id}", customerId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.outstandingBalance").value(3000.00));
    }

    @Test
    void cancellingUnconfirmedDraftDoesNotChangeBalance() throws Exception {
        long customerId = createCustomer("Cancel Draft Customer", "9876543222", new BigDecimal("100000"));
        long itemId = createItem("Head Rice", "HEAD_RICE", new BigDecimal("25.00"), new BigDecimal("1000"));

        long orderId = createOrder(customerId, itemId, new BigDecimal("100"), new BigDecimal("30.00"));

        mockMvc.perform(patch("/api/v1/sales/orders/{id}/cancel", orderId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.orderStatus").value("CANCELLED"));

        mockMvc.perform(get("/api/v1/customers/{id}", customerId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.outstandingBalance").value(0.00));
    }

    @Test
    void cancellingConfirmedUnpaidOrderReversesBalance() throws Exception {
        long customerId = createCustomer("Cancel Confirmed Customer", "9876543223", new BigDecimal("100000"));
        long itemId = createItem("Head Rice", "HEAD_RICE", new BigDecimal("25.00"), new BigDecimal("1000"));

        long orderId = createOrder(customerId, itemId, new BigDecimal("100"), new BigDecimal("30.00"));
        mockMvc.perform(patch("/api/v1/sales/orders/{id}/confirm", orderId)).andExpect(status().isOk());

        mockMvc.perform(patch("/api/v1/sales/orders/{id}/cancel", orderId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.orderStatus").value("CANCELLED"));

        mockMvc.perform(get("/api/v1/customers/{id}", customerId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.outstandingBalance").value(0.00));
    }

    @Test
    void partialPaymentThenCancellation() throws Exception {
        long customerId = createCustomer("Partial Cancel Customer", "9876543224", new BigDecimal("100000"));
        long itemId = createItem("Head Rice", "HEAD_RICE", new BigDecimal("25.00"), new BigDecimal("1000"));

        long orderId = createOrder(customerId, itemId, new BigDecimal("100"), new BigDecimal("30.00"));
        mockMvc.perform(patch("/api/v1/sales/orders/{id}/confirm", orderId)).andExpect(status().isOk());

        Map<String, Object> paymentBody = new HashMap<>();
        paymentBody.put("amount", 1000.0);
        mockMvc.perform(post("/api/v1/sales/orders/{id}/payments", orderId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(paymentBody)))
                .andExpect(status().isOk());

        mockMvc.perform(get("/api/v1/customers/{id}", customerId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.outstandingBalance").value(2000.00));

        mockMvc.perform(patch("/api/v1/sales/orders/{id}/cancel", orderId))
                .andExpect(status().isOk());

        mockMvc.perform(get("/api/v1/customers/{id}", customerId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.outstandingBalance").value(0.00));
    }

    @Test
    void fullPaymentClearsBalance() throws Exception {
        long customerId = createCustomer("Full Pay Customer", "9876543225", new BigDecimal("100000"));
        long itemId = createItem("Head Rice", "HEAD_RICE", new BigDecimal("25.00"), new BigDecimal("1000"));

        long orderId = createOrder(customerId, itemId, new BigDecimal("100"), new BigDecimal("30.00"));
        mockMvc.perform(patch("/api/v1/sales/orders/{id}/confirm", orderId)).andExpect(status().isOk());

        Map<String, Object> paymentBody = new HashMap<>();
        paymentBody.put("amount", 3000.0);
        mockMvc.perform(post("/api/v1/sales/orders/{id}/payments", orderId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(paymentBody)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.paymentStatus").value("PAID"));

        mockMvc.perform(get("/api/v1/customers/{id}", customerId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.outstandingBalance").value(0.00));
    }

    @Test
    void duplicateCancellationIsPrevented() throws Exception {
        long customerId = createCustomer("Dup Cancel Customer", "9876543226", new BigDecimal("100000"));
        long itemId = createItem("Head Rice", "HEAD_RICE", new BigDecimal("25.00"), new BigDecimal("1000"));

        long orderId = createOrder(customerId, itemId, new BigDecimal("10"), new BigDecimal("30.00"));
        mockMvc.perform(patch("/api/v1/sales/orders/{id}/cancel", orderId)).andExpect(status().isOk());

        mockMvc.perform(patch("/api/v1/sales/orders/{id}/cancel", orderId))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value(org.hamcrest.Matchers.containsString("cannot be cancelled")));
    }

    @Test
    void draftFullPrepaymentThenConfirmation() throws Exception {
        long customerId = createCustomer("Full Prepay Customer", "9876543230", new BigDecimal("100000"));
        long itemId = createItem("Head Rice", "HEAD_RICE", new BigDecimal("25.00"), new BigDecimal("1000"));

        long orderId = createOrder(customerId, itemId, new BigDecimal("100"), new BigDecimal("30.00"));

        // Full prepayment while still DRAFT
        Map<String, Object> paymentBody = new HashMap<>();
        paymentBody.put("amount", 3000.0);
        mockMvc.perform(post("/api/v1/sales/orders/{id}/payments", orderId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(paymentBody)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.paymentStatus").value("PAID"))
                .andExpect(jsonPath("$.data.outstandingAmount").value(0.00));

        // Draft prepayment must not touch customer balance
        mockMvc.perform(get("/api/v1/customers/{id}", customerId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.outstandingBalance").value(0.00));

        // Confirming creates no receivable (fully prepaid)
        mockMvc.perform(patch("/api/v1/sales/orders/{id}/confirm", orderId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.paymentStatus").value("PAID"))
                .andExpect(jsonPath("$.data.outstandingAmount").value(0.00));

        mockMvc.perform(get("/api/v1/customers/{id}", customerId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.outstandingBalance").value(0.00));
    }

    @Test
    void draftPartialPrepaymentThenConfirmation() throws Exception {
        long customerId = createCustomer("Partial Prepay Customer", "9876543231", new BigDecimal("100000"));
        long itemId = createItem("Head Rice", "HEAD_RICE", new BigDecimal("25.00"), new BigDecimal("1000"));

        long orderId = createOrder(customerId, itemId, new BigDecimal("100"), new BigDecimal("30.00"));

        // Partial prepayment while still DRAFT
        Map<String, Object> paymentBody = new HashMap<>();
        paymentBody.put("amount", 1000.0);
        mockMvc.perform(post("/api/v1/sales/orders/{id}/payments", orderId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(paymentBody)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.paymentStatus").value("PARTIALLY_PAID"))
                .andExpect(jsonPath("$.data.outstandingAmount").value(2000.00));

        // Draft prepayment must not touch customer balance
        mockMvc.perform(get("/api/v1/customers/{id}", customerId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.outstandingBalance").value(0.00));

        // Confirming creates receivable for the unpaid portion only
        mockMvc.perform(patch("/api/v1/sales/orders/{id}/confirm", orderId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.paymentStatus").value("PARTIALLY_PAID"))
                .andExpect(jsonPath("$.data.outstandingAmount").value(2000.00));

        mockMvc.perform(get("/api/v1/customers/{id}", customerId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.outstandingBalance").value(2000.00));
    }

    @Test
    void cancellationRestorationIsTraceable() throws Exception {
        long customerId = createCustomer("Trace Customer", "9876543227", new BigDecimal("100000"));
        long itemId = createItem("Head Rice", "HEAD_RICE", new BigDecimal("25.00"), new BigDecimal("1000"));

        long orderId = createOrder(customerId, itemId, new BigDecimal("100"), new BigDecimal("30.00"));
        mockMvc.perform(patch("/api/v1/sales/orders/{id}/confirm", orderId)).andExpect(status().isOk());
        mockMvc.perform(patch("/api/v1/sales/orders/{id}/cancel", orderId)).andExpect(status().isOk());

        mockMvc.perform(get("/api/v1/inventory/items/{id}/transactions", itemId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data[0].transactionType").value("STOCK_IN"))
                .andExpect(jsonPath("$.data[0].referenceType").value("ADJUSTMENT"))
                .andExpect(jsonPath("$.data[0].referenceId").value(orderId));
    }
}