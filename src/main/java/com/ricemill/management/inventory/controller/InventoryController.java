package com.ricemill.management.inventory.controller;

import com.ricemill.management.common.response.ApiResponse;
import com.ricemill.management.inventory.dto.request.InventoryItemRequestDTO;
import com.ricemill.management.inventory.dto.request.StockAdjustmentRequestDTO;
import com.ricemill.management.inventory.dto.request.StockOperationRequestDTO;
import com.ricemill.management.inventory.dto.response.InventoryItemResponseDTO;
import com.ricemill.management.inventory.dto.response.InventoryTransactionResponseDTO;
import com.ricemill.management.inventory.dto.response.StockUpdateResponseDTO;
import com.ricemill.management.inventory.enums.InventoryCategory;
import com.ricemill.management.inventory.service.InventoryService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * HTTP adapter for inventory items, stock movements and the movement ledger.
 *
 * <p>It only translates requests and responses; every stock rule lives in
 * {@link InventoryService}.</p>
 */
@RestController
@RequestMapping("/api/v1/inventory/items")
@RequiredArgsConstructor
@PreAuthorize("isAuthenticated()")
public class InventoryController {

    private final InventoryService inventoryService;

    @PostMapping
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER')")
    public ResponseEntity<ApiResponse<InventoryItemResponseDTO>> createInventoryItem(
            @Valid @RequestBody InventoryItemRequestDTO request) {

        InventoryItemResponseDTO item = inventoryService.createInventoryItem(request);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.success(HttpStatus.CREATED, "Inventory item created successfully", item));
    }

    @GetMapping
    public ResponseEntity<ApiResponse<List<InventoryItemResponseDTO>>> getAllInventoryItems() {
        List<InventoryItemResponseDTO> items = inventoryService.getAllInventoryItems();
        return ResponseEntity.ok(ApiResponse.success(HttpStatus.OK, "Inventory items retrieved successfully", items));
    }

    @GetMapping("/{id}")
    public ResponseEntity<ApiResponse<InventoryItemResponseDTO>> getInventoryItemById(@PathVariable Long id) {
        InventoryItemResponseDTO item = inventoryService.getInventoryItemById(id);
        return ResponseEntity.ok(ApiResponse.success(HttpStatus.OK, "Inventory item retrieved successfully", item));
    }

    @PutMapping("/{id}")
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER')")
    public ResponseEntity<ApiResponse<InventoryItemResponseDTO>> updateInventoryItem(
            @PathVariable Long id,
            @Valid @RequestBody InventoryItemRequestDTO request) {

        InventoryItemResponseDTO item = inventoryService.updateInventoryItem(id, request);
        return ResponseEntity.ok(ApiResponse.success(HttpStatus.OK, "Inventory item updated successfully", item));
    }

    @PatchMapping("/{id}/deactivate")
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER')")
    public ResponseEntity<ApiResponse<InventoryItemResponseDTO>> deactivateInventoryItem(@PathVariable Long id) {
        InventoryItemResponseDTO item = inventoryService.deactivateInventoryItem(id);
        return ResponseEntity.ok(ApiResponse.success(HttpStatus.OK, "Inventory item deactivated successfully", item));
    }

    @PostMapping("/{id}/stock-in")
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER')")
    public ResponseEntity<ApiResponse<StockUpdateResponseDTO>> addStock(
            @PathVariable Long id,
            @Valid @RequestBody StockOperationRequestDTO request) {

        StockUpdateResponseDTO result = inventoryService.addStock(id, request);
        return ResponseEntity.ok(ApiResponse.success(HttpStatus.OK, "Stock added successfully", result));
    }

    @PostMapping("/{id}/stock-out")
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER')")
    public ResponseEntity<ApiResponse<StockUpdateResponseDTO>> reduceStock(
            @PathVariable Long id,
            @Valid @RequestBody StockOperationRequestDTO request) {

        StockUpdateResponseDTO result = inventoryService.reduceStock(id, request);
        return ResponseEntity.ok(ApiResponse.success(HttpStatus.OK, "Stock reduced successfully", result));
    }

    @PostMapping("/{id}/adjust")
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER')")
    public ResponseEntity<ApiResponse<StockUpdateResponseDTO>> adjustStock(
            @PathVariable Long id,
            @Valid @RequestBody StockAdjustmentRequestDTO request) {

        StockUpdateResponseDTO result = inventoryService.adjustStock(id, request);
        return ResponseEntity.ok(ApiResponse.success(HttpStatus.OK, "Stock adjusted successfully", result));
    }

    @GetMapping("/{id}/stock")
    public ResponseEntity<ApiResponse<InventoryItemResponseDTO>> getCurrentStock(@PathVariable Long id) {
        InventoryItemResponseDTO item = inventoryService.getCurrentStock(id);
        return ResponseEntity.ok(ApiResponse.success(HttpStatus.OK, "Current stock retrieved successfully", item));
    }

    @GetMapping("/low-stock")
    public ResponseEntity<ApiResponse<List<InventoryItemResponseDTO>>> getLowStockItems() {
        List<InventoryItemResponseDTO> items = inventoryService.getLowStockItems();
        return ResponseEntity.ok(ApiResponse.success(HttpStatus.OK, "Low stock items retrieved successfully", items));
    }

    @GetMapping("/search")
    public ResponseEntity<ApiResponse<List<InventoryItemResponseDTO>>> searchItemsByName(
            @RequestParam String name) {

        List<InventoryItemResponseDTO> items = inventoryService.searchItemsByName(name);
        return ResponseEntity.ok(ApiResponse.success(HttpStatus.OK, "Inventory item search completed", items));
    }

    @GetMapping("/category/{category}")
    public ResponseEntity<ApiResponse<List<InventoryItemResponseDTO>>> getItemsByCategory(
            @PathVariable InventoryCategory category) {

        List<InventoryItemResponseDTO> items = inventoryService.getItemsByCategory(category);
        return ResponseEntity.ok(ApiResponse.success(HttpStatus.OK, "Category inventory items retrieved successfully", items));
    }

    @GetMapping("/{id}/transactions")
    public ResponseEntity<ApiResponse<List<InventoryTransactionResponseDTO>>> getTransactionsByItemId(
            @PathVariable Long id) {

        List<InventoryTransactionResponseDTO> transactions = inventoryService.getTransactionsByItemId(id);
        return ResponseEntity.ok(ApiResponse.success(HttpStatus.OK, "Inventory transactions retrieved successfully", transactions));
    }
}
