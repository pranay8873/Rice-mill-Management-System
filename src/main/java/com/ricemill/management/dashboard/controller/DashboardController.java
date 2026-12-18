package com.ricemill.management.dashboard.controller;

import com.ricemill.management.common.response.ApiResponse;
import com.ricemill.management.dashboard.dto.*;
import com.ricemill.management.dashboard.service.DashboardService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Locale;

@RestController
@RequestMapping("/api/v1/dashboard")
@RequiredArgsConstructor
public class DashboardController {

    private final DashboardService dashboardService;

    /** GET /api/v1/dashboard/overview - General overview statistics */
    @GetMapping("/overview")
    public ResponseEntity<ApiResponse<DashboardOverviewDTO>> getOverview() {
        DashboardOverviewDTO dto = dashboardService.getOverview();
        return ResponseEntity.ok(ApiResponse.success(HttpStatus.OK,
                "Dashboard overview retrieved successfully", dto));
    }

    /** GET /api/v1/dashboard/procurement - Procurement statistics */
    @GetMapping("/procurement")
    public ResponseEntity<ApiResponse<DashboardProcurementDTO>> getProcurementStats(
            @RequestParam(required = false) String startDate,
            @RequestParam(required = false) String endDate) {

        DashboardProcurementDTO dto = dashboardService.getProcurementStats();
        return ResponseEntity.ok(ApiResponse.success(HttpStatus.OK,
                "Procurement statistics retrieved successfully", dto));
    }

    /** GET /api/v1/dashboard/milling - Milling statistics */
    @GetMapping("/milling")
    public ResponseEntity<ApiResponse<DashboardMillingDTO>> getMillingStats(
            @RequestParam(required = false) String startDate,
            @RequestParam(required = false) String endDate) {

        DashboardMillingDTO dto = dashboardService.getMillingStats();
        return ResponseEntity.ok(ApiResponse.success(HttpStatus.OK,
                "Milling statistics retrieved successfully", dto));
    }

    /** GET /api/v1/dashboard/inventory - Inventory statistics */
    @GetMapping("/inventory")
    public ResponseEntity<ApiResponse<DashboardInventoryDTO>> getInventoryStats(
            @RequestParam(required = false) String startDate,
            @RequestParam(required = false) String endDate) {

        DashboardInventoryDTO dto = dashboardService.getInventoryStats();
        return ResponseEntity.ok(ApiResponse.success(HttpStatus.OK,
                "Inventory statistics retrieved successfully", dto));
    }

    /** GET /api/v1/dashboard/sales - Sales statistics */
    @GetMapping("/sales")
    public ResponseEntity<ApiResponse<DashboardSalesDTO>> getSalesStats(
            @RequestParam(required = false) String startDate,
            @RequestParam(required = false) String endDate) {

        DashboardSalesDTO dto = dashboardService.getSalesStats();
        return ResponseEntity.ok(ApiResponse.success(HttpStatus.OK,
                "Sales statistics retrieved successfully", dto));
    }

    /** GET /api/v1/dashboard/accounting - Accounting statistics */
    @GetMapping("/accounting")
    public ResponseEntity<ApiResponse<DashboardAccountingDTO>> getAccountingStats(
            @RequestParam(required = false) String startDate,
            @RequestParam(required = false) String endDate) {

        DashboardAccountingDTO dto = dashboardService.getAccountingStats();
        return ResponseEntity.ok(ApiResponse.success(HttpStatus.OK,
                "Accounting statistics retrieved successfully", dto));
    }

    /** GET /api/v1/dashboard/recent-activities - Recent activities */
    @GetMapping("/recent-activities")
    public ResponseEntity<ApiResponse<List<DashboardRecentActivityDTO>>> getRecentActivities() {
        List<DashboardRecentActivityDTO> activities = dashboardService.getRecentActivities();
        return ResponseEntity.ok(ApiResponse.success(HttpStatus.OK,
                "Recent activities retrieved successfully", activities));
    }
}