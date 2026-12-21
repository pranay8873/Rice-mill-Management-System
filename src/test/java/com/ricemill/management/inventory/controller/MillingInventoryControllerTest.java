package com.ricemill.management.inventory.controller;

import com.ricemill.management.common.exception.ResourceNotFoundException;
import com.ricemill.management.inventory.dto.response.InventoryTransactionResponseDTO;
import com.ricemill.management.inventory.dto.response.MillingBatchInventoryResponseDTO;
import com.ricemill.management.inventory.enums.ReferenceType;
import com.ricemill.management.inventory.enums.TransactionType;
import com.ricemill.management.inventory.service.MillingInventoryService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Web slice tests for the milling-to-inventory posting endpoint.
 */
@WebMvcTest(MillingInventoryController.class)
@AutoConfigureMockMvc(addFilters = false)
@WithMockUser(roles = "MANAGER")
class MillingInventoryControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private MillingInventoryService millingInventoryService;

    @Test
    void postingABatchReturnsTheMovementsItCreated() throws Exception {
        when(millingInventoryService.postMillingBatchOutput(7L)).thenReturn(
                new MillingBatchInventoryResponseDTO(7L, "MILL-2026-0001", false, 1,
                        List.of(transaction())));

        mockMvc.perform(post("/api/v1/inventory/milling-batches/7/post"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.message").value(
                        "Milling batch output posted to inventory successfully"))
                .andExpect(jsonPath("$.data.millingBatchId").value(7))
                .andExpect(jsonPath("$.data.batchCode").value("MILL-2026-0001"))
                .andExpect(jsonPath("$.data.alreadyPosted").value(false))
                .andExpect(jsonPath("$.data.itemsPosted").value(1))
                .andExpect(jsonPath("$.data.transactions[0].referenceType").value("MILLING"));
    }

    @Test
    void postingTwiceReportsThatNothingChanged() throws Exception {
        when(millingInventoryService.postMillingBatchOutput(7L)).thenReturn(
                new MillingBatchInventoryResponseDTO(7L, "MILL-2026-0001", true, 0,
                        List.of(transaction())));

        mockMvc.perform(post("/api/v1/inventory/milling-batches/7/post"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.message").value(
                        "Milling batch output was already posted to inventory"))
                .andExpect(jsonPath("$.data.alreadyPosted").value(true))
                .andExpect(jsonPath("$.data.itemsPosted").value(0));
    }

    @Test
    void unknownBatchReturns404() throws Exception {
        when(millingInventoryService.postMillingBatchOutput(99L))
                .thenThrow(ResourceNotFoundException.of("MillingBatch", "id", 99L));

        mockMvc.perform(post("/api/v1/inventory/milling-batches/99/post"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.message").value("MillingBatch not found with id: '99'"));
    }

    private InventoryTransactionResponseDTO transaction() {
        InventoryTransactionResponseDTO response = new InventoryTransactionResponseDTO();
        response.setId(1L);
        response.setInventoryItemId(3L);
        response.setItemCode("ITM000003");
        response.setItemName("Head Rice");
        response.setTransactionType(TransactionType.STOCK_IN);
        response.setQuantity(new BigDecimal("600.000"));
        response.setUnitCost(new BigDecimal("25.00"));
        response.setTotalCost(new BigDecimal("15000.00"));
        response.setTransactionDate(LocalDateTime.of(2026, 2, 10, 9, 0));
        response.setReferenceType(ReferenceType.MILLING);
        response.setReferenceId(7L);
        return response;
    }
}
