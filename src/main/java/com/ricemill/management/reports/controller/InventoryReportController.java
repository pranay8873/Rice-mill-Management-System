package com.ricemill.management.reports.controller;

import com.ricemill.management.common.response.ApiResponse;
import com.ricemill.management.inventory.dto.report.InventorySummaryDTO;
import com.ricemill.management.inventory.dto.response.InventoryItemResponseDTO;
import com.ricemill.management.inventory.service.report.InventoryReportService;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDateTime;
import java.util.List;

@RestController
@RequestMapping("/api/v1/reports")
public class InventoryReportController {

    private final InventoryReportService inventoryReportService;

    public InventoryReportController(InventoryReportService inventoryReportService) {
        this.inventoryReportService = inventoryReportService;
    }

    /** GET /api/v1/reports/inventory/summary - Get inventory summary */
    @GetMapping("/inventory/summary")
    public ResponseEntity<ApiResponse<InventorySummaryDTO>> getInventorySummary() {
        InventorySummaryDTO summary = inventoryReportService.getInventorySummary();
        return ResponseEntity.ok(ApiResponse.success(HttpStatus.OK, "Inventory summary retrieved successfully", summary));
    }

    /** GET /api/v1/reports/inventory/low-stock - Get low stock items */
    @GetMapping("/inventory/low-stock")
    public ResponseEntity<ApiResponse<List<InventoryItemResponseDTO>>> getLowStockItems() {
        List<InventoryItemResponseDTO> items = inventoryReportService.getLowStockItems();
        return ResponseEntity.ok(ApiResponse.success(HttpStatus.OK, "Low stock items retrieved successfully", items));
    }
}