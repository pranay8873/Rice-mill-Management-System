package com.ricemill.management.reports.controller;

import com.ricemill.management.common.response.ApiResponse;
import com.ricemill.management.milling.dto.report.MillingBatchSummaryDTO;
import com.ricemill.management.milling.dto.report.MillingProductionSummaryDTO;
import com.ricemill.management.milling.dto.report.BatchWiseProductionDTO;
import com.ricemill.management.milling.service.report.MillingBatchReportService;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;
import java.util.List;

@RestController
@RequestMapping("/api/v1/reports")
public class ReportsController {

    private final MillingBatchReportService millingBatchReportService;

    public ReportsController(MillingBatchReportService millingBatchReportService) {
        this.millingBatchReportService = millingBatchReportService;
    }

    /** GET /api/v1/reports/milling/summary/{batchId} - Get milling batch summary */
    @GetMapping("/milling/summary/{batchId}")
    public ResponseEntity<ApiResponse<MillingBatchSummaryDTO>> getMillingBatchSummary(
            @PathVariable Long batchId) {
        MillingBatchSummaryDTO summary = millingBatchReportService.getMillingBatchSummary(batchId);
        return ResponseEntity.ok(ApiResponse.success(HttpStatus.OK, "Milling batch summary retrieved successfully", summary));
    }

    /** GET /api/v1/reports/milling/production - Get milling production summary */
    @GetMapping("/milling/production")
    public ResponseEntity<ApiResponse<MillingProductionSummaryDTO>> getMillingProductionSummary(
            @RequestParam(required = false) String startDate,
            @RequestParam(required = false) String endDate) {
        LocalDate start = startDate != null ? LocalDate.parse(startDate) : null;
        LocalDate end = endDate != null ? LocalDate.parse(endDate) : null;
        MillingProductionSummaryDTO summary = millingBatchReportService.getProductionSummary(start, end);
        return ResponseEntity.ok(ApiResponse.success(HttpStatus.OK, "Milling production summary retrieved successfully", summary));
    }

    /** GET /api/v1/reports/milling/batch-wise - Get batch-wise production report */
    @GetMapping("/milling/batch-wise")
    public ResponseEntity<ApiResponse<List<BatchWiseProductionDTO>>> getBatchWiseProduction(
            @RequestParam(required = false) Long farmerId,
            @RequestParam(required = false) String startDate,
            @RequestParam(required = false) String endDate) {
        List<BatchWiseProductionDTO> reports;
        if (farmerId != null) {
            reports = millingBatchReportService.getBatchWiseProductionByFarmer(farmerId);
        } else if (startDate != null && endDate != null) {
            reports = millingBatchReportService.getBatchWiseProductionByDateRange(
                    LocalDate.parse(startDate), LocalDate.parse(endDate));
        } else {
            reports = millingBatchReportService.getBatchWiseProduction();
        }
        return ResponseEntity.ok(ApiResponse.success(HttpStatus.OK, "Batch-wise production report retrieved successfully", reports));
    }
}