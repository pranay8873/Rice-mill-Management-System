package com.ricemill.management.reports.controller;

import com.ricemill.management.common.response.ApiResponse;
import com.ricemill.management.procurement.dto.report.FarmerProcurementReportDTO;
import com.ricemill.management.procurement.service.report.FarmerProcurementReportService;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;
import java.util.List;

@RestController
@RequestMapping("/api/v1/reports")
public class FarmerProcurementReportController {

    private final FarmerProcurementReportService farmerProcurementReportService;

    public FarmerProcurementReportController(FarmerProcurementReportService farmerProcurementReportService) {
        this.farmerProcurementReportService = farmerProcurementReportService;
    }

    /** GET /api/v1/reports/farmer-procurement/summary/{farmerId} - Get farmer procurement summary */
    @GetMapping("/farmer-procurement/summary/{farmerId}")
    public ResponseEntity<ApiResponse<FarmerProcurementReportDTO>> getFarmerProcurementSummary(
            @PathVariable Long farmerId) {
        FarmerProcurementReportDTO summary = farmerProcurementReportService.getFarmerProcurementSummary(farmerId);
        return ResponseEntity.ok(ApiResponse.success(HttpStatus.OK, "Farmer procurement summary retrieved successfully", summary));
    }

    /** GET /api/v1/reports/farmer-procurement/by-date-range - Get procurements by date range */
    @GetMapping("/farmer-procurement/by-date-range")
    public ResponseEntity<ApiResponse<List<FarmerProcurementReportDTO>>> getProcurementsByDateRange(
            @RequestParam String startDate,
            @RequestParam String endDate) {
        LocalDate start = LocalDate.parse(startDate);
        LocalDate end = LocalDate.parse(endDate);
        List<FarmerProcurementReportDTO> reports = farmerProcurementReportService.getProcurementsByDateRange(start, end);
        return ResponseEntity.ok(ApiResponse.success(HttpStatus.OK, "Procurements by date range retrieved successfully", reports));
    }
}