package com.ricemill.management.reports.controller;

import com.ricemill.management.common.response.ApiResponse;
import com.ricemill.management.sales.dto.report.SalesSummaryDTO;
import com.ricemill.management.sales.service.report.SalesReportService;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;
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

    /** GET /api/v1/reports/sales/outstanding - Get outstanding orders */
    @GetMapping("/sales/outstanding")
    public ResponseEntity<ApiResponse<List<Object[]>>> getOutstandingOrders() {
        List<Object[]> orders = salesReportService.getOutstandingOrders();
        return ResponseEntity.ok(ApiResponse.success(HttpStatus.OK, "Outstanding orders retrieved successfully", orders));
    }

    /** GET /api/v1/reports/sales/payment-status - Get order payment status */
    @GetMapping("/sales/payment-status")
    public ResponseEntity<ApiResponse<List<Object[]>>> getOrderPaymentStatus() {
        List<Object[]> orders = salesReportService.getOrderPaymentStatus();
        return ResponseEntity.ok(ApiResponse.success(HttpStatus.OK, "Order payment status retrieved successfully", orders));
    }
}