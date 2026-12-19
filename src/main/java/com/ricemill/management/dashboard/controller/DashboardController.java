package com.ricemill.management.dashboard.controller;

import com.ricemill.management.common.response.ApiResponse;
import com.ricemill.management.dashboard.dto.*;
import com.ricemill.management.dashboard.service.DashboardService;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.List;
import java.util.Locale;

@RestController
@RequestMapping("/api/v1/dashboard")
@RequiredArgsConstructor
@PreAuthorize("isAuthenticated()")
public class DashboardController {

    private final DashboardService dashboardService;

    private ResponseEntity<ApiResponse<?>> validateDates(String startDate, String endDate) {
        LocalDate start = null;
        LocalDate end = null;
        try {
            if (startDate != null && !startDate.isBlank()) {
                start = LocalDate.parse(startDate);
            }
            if (endDate != null && !endDate.isBlank()) {
                end = LocalDate.parse(endDate);
            }
        } catch (DateTimeParseException e) {
            return ResponseEntity.badRequest().body(ApiResponse.failure(HttpStatus.BAD_REQUEST,
                    "Invalid date format. Expected yyyy-MM-dd", null));
        }
        if (start != null && end != null && start.isAfter(end)) {
            return ResponseEntity.badRequest().body(ApiResponse.failure(HttpStatus.BAD_REQUEST,
                    "startDate must not be after endDate", null));
        }
        return null;
    }

    /** GET /api/v1/dashboard/overview - General overview statistics */
    @GetMapping("/overview")
    public ResponseEntity<?> getOverview(
            @RequestParam(required = false) String startDate,
            @RequestParam(required = false) String endDate) {
        ResponseEntity<ApiResponse<?>> err = validateDates(startDate, endDate);
        if (err != null) return err;
        DashboardOverviewDTO dto = dashboardService.getOverview(startDate, endDate);
        return ResponseEntity.ok(ApiResponse.success(HttpStatus.OK,
                "Dashboard overview retrieved successfully", dto));
    }

    /** GET /api/v1/dashboard/procurement - Procurement statistics */
    @GetMapping("/procurement")
    public ResponseEntity<?> getProcurementStats(
            @RequestParam(required = false) String startDate,
            @RequestParam(required = false) String endDate) {
        ResponseEntity<ApiResponse<?>> err = validateDates(startDate, endDate);
        if (err != null) return err;
        DashboardProcurementDTO dto = dashboardService.getProcurementStats(startDate, endDate);
        return ResponseEntity.ok(ApiResponse.success(HttpStatus.OK,
                "Procurement statistics retrieved successfully", dto));
    }

    /** GET /api/v1/dashboard/milling - Milling statistics */
    @GetMapping("/milling")
    public ResponseEntity<?> getMillingStats(
            @RequestParam(required = false) String startDate,
            @RequestParam(required = false) String endDate) {
        ResponseEntity<ApiResponse<?>> err = validateDates(startDate, endDate);
        if (err != null) return err;
        DashboardMillingDTO dto = dashboardService.getMillingStats(startDate, endDate);
        return ResponseEntity.ok(ApiResponse.success(HttpStatus.OK,
                "Milling statistics retrieved successfully", dto));
    }

    /** GET /api/v1/dashboard/inventory - Inventory statistics */
    @GetMapping("/inventory")
    public ResponseEntity<?> getInventoryStats(
            @RequestParam(required = false) String startDate,
            @RequestParam(required = false) String endDate) {
        ResponseEntity<ApiResponse<?>> err = validateDates(startDate, endDate);
        if (err != null) return err;
        DashboardInventoryDTO dto = dashboardService.getInventoryStats(startDate, endDate);
        return ResponseEntity.ok(ApiResponse.success(HttpStatus.OK,
                "Inventory statistics retrieved successfully", dto));
    }

    /** GET /api/v1/dashboard/sales - Sales statistics */
    @GetMapping("/sales")
    public ResponseEntity<?> getSalesStats(
            @RequestParam(required = false) String startDate,
            @RequestParam(required = false) String endDate) {
        ResponseEntity<ApiResponse<?>> err = validateDates(startDate, endDate);
        if (err != null) return err;
        DashboardSalesDTO dto = dashboardService.getSalesStats(startDate, endDate);
        return ResponseEntity.ok(ApiResponse.success(HttpStatus.OK,
                "Sales statistics retrieved successfully", dto));
    }

    /** GET /api/v1/dashboard/accounting - Accounting statistics */
    @GetMapping("/accounting")
    @PreAuthorize("hasAnyRole('ADMIN', 'ACCOUNTANT', 'MANAGER')")
    public ResponseEntity<?> getAccountingStats(
            @RequestParam(required = false) String startDate,
            @RequestParam(required = false) String endDate) {
        ResponseEntity<ApiResponse<?>> err = validateDates(startDate, endDate);
        if (err != null) return err;
        DashboardAccountingDTO dto = dashboardService.getAccountingStats(startDate, endDate);
        return ResponseEntity.ok(ApiResponse.success(HttpStatus.OK,
                "Accounting statistics retrieved successfully", dto));
    }

    /** GET /api/v1/dashboard/recent-activities - Recent activities */
    @GetMapping("/recent-activities")
    public ResponseEntity<?> getRecentActivities(
            @RequestParam(required = false) String startDate,
            @RequestParam(required = false) String endDate) {
        ResponseEntity<ApiResponse<?>> err = validateDates(startDate, endDate);
        if (err != null) return err;
        List<DashboardRecentActivityDTO> activities = dashboardService.getRecentActivities(startDate, endDate);
        return ResponseEntity.ok(ApiResponse.success(HttpStatus.OK,
                "Recent activities retrieved successfully", activities));
    }
}