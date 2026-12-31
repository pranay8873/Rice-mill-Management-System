package com.ricemill.management.reports.controller;

import com.ricemill.management.common.response.ApiResponse;
import com.ricemill.management.sales.dto.report.SalesSummaryDTO;
import com.ricemill.management.sales.service.report.SalesReportService;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.List;

@RestController
@RequestMapping("/api/v1/reports")
public class SalesReportController {

    private final SalesReportService salesReportService;

    public SalesReportController(SalesReportService salesReportService) {
        this.salesReportService = salesReportService;
    }

    /** GET /api/v1/reports/sales/summary - Get sales summary */
    @GetMapping("/sales/summary")
    public ResponseEntity<ApiResponse<SalesSummaryDTO>> getSalesSummary() {
        SalesSummaryDTO summary = salesReportService.getSalesSummary();
        return ResponseEntity.ok(ApiResponse.success(HttpStatus.OK, "Sales summary retrieved successfully", summary));
    }

    /** GET /api/v1/reports/sales/summary-by-date - Get sales summary by date range */
    @GetMapping("/sales/summary-by-date")
    public ResponseEntity<ApiResponse<SalesSummaryDTO>> getSalesSummaryByDateRange(
            @RequestParam String startDate,
            @RequestParam String endDate) {
        LocalDate start = LocalDate.parse(startDate);
        LocalDate end = LocalDate.parse(endDate);
        SalesSummaryDTO summary = salesReportService.getSalesSummaryByDateRange(start, end);
        return ResponseEntity.ok(ApiResponse.success(HttpStatus.OK, "Sales summary by date range retrieved successfully", summary));
    }

    /** GET /api/v1/reports/sales/outstanding - Get outstanding orders (optional fromDate/toDate) */
    @GetMapping("/sales/outstanding")
    public ResponseEntity<ApiResponse<List<Object[]>>> getOutstandingOrders(
            @RequestParam(required = false) String fromDate,
            @RequestParam(required = false) String toDate) {
        LocalDate start = parseDate("fromDate", fromDate);
        LocalDate end = parseDate("toDate", toDate);
        validateDateRange(start, end);
        List<Object[]> orders = salesReportService.getOutstandingOrders(start, end);
        return ResponseEntity.ok(ApiResponse.success(HttpStatus.OK, "Outstanding orders retrieved successfully", orders));
    }

    /** GET /api/v1/reports/sales/payment-status - Get order payment status (optional fromDate/toDate) */
    @GetMapping("/sales/payment-status")
    public ResponseEntity<ApiResponse<List<Object[]>>> getOrderPaymentStatus(
            @RequestParam(required = false) String fromDate,
            @RequestParam(required = false) String toDate) {
        LocalDate start = parseDate("fromDate", fromDate);
        LocalDate end = parseDate("toDate", toDate);
        validateDateRange(start, end);
        List<Object[]> orders = salesReportService.getOrderPaymentStatus(start, end);
        return ResponseEntity.ok(ApiResponse.success(HttpStatus.OK, "Order payment status retrieved successfully", orders));
    }

    private LocalDate parseDate(String paramName, String value) {
        if (value == null || value.trim().isEmpty()) {
            return null;
        }
        try {
            return LocalDate.parse(value.trim());
        } catch (DateTimeParseException ex) {
            throw new IllegalArgumentException("Invalid date format for " + paramName
                    + ": expected yyyy-MM-dd, got '" + value + "'");
        }
    }

    private void validateDateRange(LocalDate start, LocalDate end) {
        if (start != null && end != null && start.isAfter(end)) {
            throw new IllegalArgumentException("fromDate must not be after toDate");
        }
    }
}