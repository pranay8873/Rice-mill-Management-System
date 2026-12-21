package com.ricemill.management.inventory.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.ricemill.management.common.exception.DuplicateItemCodeException;
import com.ricemill.management.common.exception.InsufficientStockException;
import com.ricemill.management.common.exception.ResourceNotFoundException;
import com.ricemill.management.inventory.dto.request.InventoryItemRequestDTO;
import com.ricemill.management.inventory.dto.request.StockAdjustmentRequestDTO;
import com.ricemill.management.inventory.dto.request.StockOperationRequestDTO;
import com.ricemill.management.inventory.dto.response.InventoryItemResponseDTO;
import com.ricemill.management.inventory.dto.response.InventoryTransactionResponseDTO;
import com.ricemill.management.inventory.dto.response.StockUpdateResponseDTO;
import com.ricemill.management.inventory.enums.InventoryCategory;
import com.ricemill.management.inventory.enums.ReferenceType;
import com.ricemill.management.inventory.enums.TransactionType;
import com.ricemill.management.inventory.enums.UnitOfMeasurement;
import com.ricemill.management.inventory.service.InventoryService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Web slice tests for the Inventory API: status codes, validation, the {@code ApiResponse}
 * envelope and exception mapping.
 */
@WebMvcTest(InventoryController.class)
@AutoConfigureMockMvc(addFilters = false)
@WithMockUser(roles = "MANAGER")
class InventoryControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @MockitoBean
    private InventoryService inventoryService;

    @Test
    void postCreatesItemAndReturns201() throws Exception {
        when(inventoryService.createInventoryItem(any(InventoryItemRequestDTO.class)))
                .thenReturn(itemResponse());

        mockMvc.perform(post("/api/v1/inventory/items")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(itemRequest())))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.status").value(201))
                .andExpect(jsonPath("$.message").value("Inventory item created successfully"))
                .andExpect(jsonPath("$.data.itemCode").value("ITM000001"))
                .andExpect(jsonPath("$.data.category").value("HEAD_RICE"))
                .andExpect(jsonPath("$.data.unitOfMeasurement").value("KG"))
                .andExpect(jsonPath("$.data.currentStock").value(100.000))
                .andExpect(jsonPath("$.data.stockValue").value(2500.00))
                .andExpect(jsonPath("$.data.lowStock").value(true));

        verify(inventoryService).createInventoryItem(any(InventoryItemRequestDTO.class));
    }

    @Test
    void getAllReturns200() throws Exception {
        when(inventoryService.getAllInventoryItems()).thenReturn(List.of(itemResponse()));

        mockMvc.perform(get("/api/v1/inventory/items"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.length()").value(1))
                .andExpect(jsonPath("$.data[0].itemName").value("Head Rice"));
    }

    @Test
    void getByIdReturns200() throws Exception {
        when(inventoryService.getInventoryItemById(1L)).thenReturn(itemResponse());

        mockMvc.perform(get("/api/v1/inventory/items/1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.id").value(1))
                .andExpect(jsonPath("$.data.minimumStockLevel").value(100.000))
                .andExpect(jsonPath("$.data.maximumStockLevel").value(1000.000));
    }

    @Test
    void putReturns200() throws Exception {
        when(inventoryService.updateInventoryItem(eq(1L), any(InventoryItemRequestDTO.class)))
                .thenReturn(itemResponse());

        mockMvc.perform(put("/api/v1/inventory/items/1")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(itemRequest())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.message").value("Inventory item updated successfully"));
    }

    @Test
    void patchDeactivateReturns200() throws Exception {
        when(inventoryService.deactivateInventoryItem(1L)).thenReturn(itemResponse());

        mockMvc.perform(patch("/api/v1/inventory/items/1/deactivate"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.message").value("Inventory item deactivated successfully"));
    }

    @Test
    void stockInReturns200() throws Exception {
        when(inventoryService.addStock(eq(1L), any(StockOperationRequestDTO.class)))
                .thenReturn(stockUpdate());

        mockMvc.perform(post("/api/v1/inventory/items/1/stock-in")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(stockOperation("50.000"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.message").value("Stock added successfully"))
                .andExpect(jsonPath("$.data.previousStock").value(100.000))
                .andExpect(jsonPath("$.data.item.currentStock").value(150.000))
                .andExpect(jsonPath("$.data.transaction.transactionType").value("STOCK_IN"));
    }

    @Test
    void stockOutReturns200() throws Exception {
        when(inventoryService.reduceStock(eq(1L), any(StockOperationRequestDTO.class)))
                .thenReturn(stockUpdate());

        mockMvc.perform(post("/api/v1/inventory/items/1/stock-out")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(stockOperation("50.000"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.message").value("Stock reduced successfully"))
                .andExpect(jsonPath("$.data.transaction.referenceType").value("MANUAL"));
    }

    @Test
    void adjustReturns200() throws Exception {
        when(inventoryService.adjustStock(eq(1L), any(StockAdjustmentRequestDTO.class)))
                .thenReturn(stockUpdate());

        StockAdjustmentRequestDTO request = new StockAdjustmentRequestDTO();
        request.setNewQuantity(new BigDecimal("175.000"));
        request.setReason("Physical count");

        mockMvc.perform(post("/api/v1/inventory/items/1/adjust")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.message").value("Stock adjusted successfully"));
    }

    @Test
    void currentStockReturns200() throws Exception {
        when(inventoryService.getCurrentStock(1L)).thenReturn(itemResponse());

        mockMvc.perform(get("/api/v1/inventory/items/1/stock"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.currentStock").value(100.000));
    }

    @Test
    void lowStockReturns200() throws Exception {
        when(inventoryService.getLowStockItems()).thenReturn(List.of(itemResponse()));

        mockMvc.perform(get("/api/v1/inventory/items/low-stock"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.length()").value(1))
                .andExpect(jsonPath("$.data[0].lowStock").value(true));
    }

    @Test
    void searchReturns200() throws Exception {
        when(inventoryService.searchItemsByName("Head")).thenReturn(List.of(itemResponse()));

        mockMvc.perform(get("/api/v1/inventory/items/search").param("name", "Head"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.length()").value(1));
    }

    @Test
    void categoryReturns200() throws Exception {
        when(inventoryService.getItemsByCategory(InventoryCategory.HEAD_RICE))
                .thenReturn(List.of(itemResponse()));

        mockMvc.perform(get("/api/v1/inventory/items/category/HEAD_RICE"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.length()").value(1))
                .andExpect(jsonPath("$.data[0].category").value("HEAD_RICE"));
    }

    @Test
    void transactionsReturn200() throws Exception {
        when(inventoryService.getTransactionsByItemId(1L)).thenReturn(List.of(transactionResponse()));

        mockMvc.perform(get("/api/v1/inventory/items/1/transactions"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.length()").value(1))
                .andExpect(jsonPath("$.data[0].itemCode").value("ITM000001"))
                .andExpect(jsonPath("$.data[0].quantity").value(50.000));
    }

    @Test
    void invalidRequestReturns400() throws Exception {
        InventoryItemRequestDTO invalid = new InventoryItemRequestDTO();
        invalid.setItemName("");

        mockMvc.perform(post("/api/v1/inventory/items")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(invalid)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.errors.itemName").exists())
                .andExpect(jsonPath("$.errors.category").exists())
                .andExpect(jsonPath("$.errors.unitOfMeasurement").exists())
                .andExpect(jsonPath("$.errors.unitCost").exists());
    }

    @Test
    void invalidStockOperationReturns400() throws Exception {
        StockOperationRequestDTO invalid = new StockOperationRequestDTO();
        invalid.setQuantity(BigDecimal.ZERO);

        mockMvc.perform(post("/api/v1/inventory/items/1/stock-in")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(invalid)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.quantity").exists());
    }

    @Test
    void insufficientStockReturns409() throws Exception {
        when(inventoryService.reduceStock(eq(1L), any(StockOperationRequestDTO.class)))
                .thenThrow(new InsufficientStockException("ITM000001",
                        new BigDecimal("100.000"), new BigDecimal("150.000")));

        mockMvc.perform(post("/api/v1/inventory/items/1/stock-out")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(stockOperation("150.000"))))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message").value(
                        "Insufficient stock for item 'ITM000001': available 100.000, requested 150.000"));
    }

    @Test
    void duplicateItemCodeReturns409() throws Exception {
        when(inventoryService.createInventoryItem(any(InventoryItemRequestDTO.class)))
                .thenThrow(new DuplicateItemCodeException("ITM000001"));

        mockMvc.perform(post("/api/v1/inventory/items")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(itemRequest())))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message").value(
                        "An inventory item with code 'ITM000001' already exists"));
    }

    @Test
    void missingItemReturns404() throws Exception {
        when(inventoryService.getInventoryItemById(99L))
                .thenThrow(ResourceNotFoundException.of("InventoryItem", "id", 99L));

        mockMvc.perform(get("/api/v1/inventory/items/99"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.message").value("InventoryItem not found with id: '99'"));
    }

    private InventoryItemRequestDTO itemRequest() {
        InventoryItemRequestDTO request = new InventoryItemRequestDTO();
        request.setItemName("Head Rice");
        request.setCategory(InventoryCategory.HEAD_RICE);
        request.setUnitOfMeasurement(UnitOfMeasurement.KG);
        request.setMinimumStockLevel(new BigDecimal("100.000"));
        request.setMaximumStockLevel(new BigDecimal("1000.000"));
        request.setUnitCost(new BigDecimal("25.00"));
        return request;
    }

    private StockOperationRequestDTO stockOperation(String quantity) {
        StockOperationRequestDTO request = new StockOperationRequestDTO();
        request.setQuantity(new BigDecimal(quantity));
        request.setNotes("Goods received");
        return request;
    }

    private InventoryItemResponseDTO itemResponse() {
        InventoryItemResponseDTO response = new InventoryItemResponseDTO();
        response.setId(1L);
        response.setItemCode("ITM000001");
        response.setItemName("Head Rice");
        response.setCategory(InventoryCategory.HEAD_RICE);
        response.setUnitOfMeasurement(UnitOfMeasurement.KG);
        response.setCurrentStock(new BigDecimal("100.000"));
        response.setMinimumStockLevel(new BigDecimal("100.000"));
        response.setMaximumStockLevel(new BigDecimal("1000.000"));
        response.setUnitCost(new BigDecimal("25.00"));
        response.setStockValue(new BigDecimal("2500.00"));
        response.setLowStock(true);
        response.setActive(true);
        return response;
    }

    private InventoryTransactionResponseDTO transactionResponse() {
        InventoryTransactionResponseDTO response = new InventoryTransactionResponseDTO();
        response.setId(5L);
        response.setInventoryItemId(1L);
        response.setItemCode("ITM000001");
        response.setItemName("Head Rice");
        response.setTransactionType(TransactionType.STOCK_IN);
        response.setQuantity(new BigDecimal("50.000"));
        response.setUnitCost(new BigDecimal("25.00"));
        response.setTotalCost(new BigDecimal("1250.00"));
        response.setTransactionDate(LocalDateTime.of(2026, 2, 10, 9, 0));
        response.setReferenceType(ReferenceType.MANUAL);
        return response;
    }

    private StockUpdateResponseDTO stockUpdate() {
        InventoryItemResponseDTO item = itemResponse();
        item.setCurrentStock(new BigDecimal("150.000"));
        return new StockUpdateResponseDTO(item, transactionResponse(), new BigDecimal("100.000"));
    }
}
