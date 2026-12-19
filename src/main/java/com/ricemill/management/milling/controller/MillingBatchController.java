package com.ricemill.management.milling.controller;

import com.ricemill.management.common.response.ApiResponse;
import com.ricemill.management.milling.dto.request.MillingBatchRequestDTO;
import com.ricemill.management.milling.dto.response.FarmerMillingSummaryDTO;
import com.ricemill.management.milling.dto.response.MillingBatchResponseDTO;
import com.ricemill.management.milling.service.MillingBatchService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.format.annotation.DateTimeFormat;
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

import java.time.LocalDate;
import java.util.List;

/**
 * HTTP adapter for milling batch operations. It translates requests and responses only; every
 * calculation and business rule lives in {@link MillingBatchService}.
 */
@RestController
@RequestMapping("/api/v1/milling-batches")
@RequiredArgsConstructor
@PreAuthorize("isAuthenticated()")
public class MillingBatchController {

    private final MillingBatchService millingBatchService;

    @PostMapping
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER', 'OPERATOR')")
    public ResponseEntity<ApiResponse<MillingBatchResponseDTO>> createMillingBatch(
            @Valid @RequestBody MillingBatchRequestDTO request) {

        MillingBatchResponseDTO batch = millingBatchService.createMillingBatch(request);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.success(HttpStatus.CREATED, "Milling batch recorded successfully", batch));
    }

    @GetMapping
    public ResponseEntity<ApiResponse<List<MillingBatchResponseDTO>>> getAllMillingBatches() {
        List<MillingBatchResponseDTO> batches = millingBatchService.getAllMillingBatches();
        return ResponseEntity.ok(ApiResponse.success(HttpStatus.OK, "Milling batches retrieved successfully", batches));
    }

    @GetMapping("/{id}")
    public ResponseEntity<ApiResponse<MillingBatchResponseDTO>> getMillingBatchById(@PathVariable Long id) {
        MillingBatchResponseDTO batch = millingBatchService.getMillingBatchById(id);
        return ResponseEntity.ok(ApiResponse.success(HttpStatus.OK, "Milling batch retrieved successfully", batch));
    }

    @PutMapping("/{id}")
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER', 'OPERATOR')")
    public ResponseEntity<ApiResponse<MillingBatchResponseDTO>> updateMillingBatch(
            @PathVariable Long id,
            @Valid @RequestBody MillingBatchRequestDTO request) {

        MillingBatchResponseDTO batch = millingBatchService.updateMillingBatch(id, request);
        return ResponseEntity.ok(ApiResponse.success(HttpStatus.OK, "Milling batch updated successfully", batch));
    }

    @PatchMapping("/{id}/deactivate")
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER', 'OPERATOR')")
    public ResponseEntity<ApiResponse<MillingBatchResponseDTO>> deactivateMillingBatch(@PathVariable Long id) {
        MillingBatchResponseDTO batch = millingBatchService.deactivateMillingBatch(id);
        return ResponseEntity.ok(ApiResponse.success(HttpStatus.OK, "Milling batch deactivated successfully", batch));
    }

    @GetMapping("/farmer/{farmerId}")
    public ResponseEntity<ApiResponse<List<MillingBatchResponseDTO>>> getMillingBatchesByFarmer(
            @PathVariable Long farmerId) {

        List<MillingBatchResponseDTO> batches = millingBatchService.getMillingBatchesByFarmer(farmerId);
        return ResponseEntity.ok(ApiResponse.success(HttpStatus.OK, "Farmer milling batches retrieved successfully", batches));
    }

    @GetMapping("/procurement/{procurementId}")
    public ResponseEntity<ApiResponse<List<MillingBatchResponseDTO>>> getMillingBatchesByProcurement(
            @PathVariable Long procurementId) {

        List<MillingBatchResponseDTO> batches = millingBatchService.getMillingBatchesByProcurement(procurementId);
        return ResponseEntity.ok(ApiResponse.success(HttpStatus.OK, "Procurement milling batches retrieved successfully", batches));
    }

    @GetMapping("/date-range")
    public ResponseEntity<ApiResponse<List<MillingBatchResponseDTO>>> getMillingBatchesBetweenDates(
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate startDate,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate endDate) {

        List<MillingBatchResponseDTO> batches =
                millingBatchService.getMillingBatchesBetweenDates(startDate, endDate);
        return ResponseEntity.ok(ApiResponse.success(HttpStatus.OK, "Milling batches retrieved for date range", batches));
    }

    @GetMapping("/search")
    public ResponseEntity<ApiResponse<List<MillingBatchResponseDTO>>> searchByFarmerName(
            @RequestParam String farmerName) {

        List<MillingBatchResponseDTO> batches = millingBatchService.searchByFarmerName(farmerName);
        return ResponseEntity.ok(ApiResponse.success(HttpStatus.OK, "Milling batch search completed", batches));
    }

    @GetMapping("/farmer/{farmerId}/summary")
    public ResponseEntity<ApiResponse<FarmerMillingSummaryDTO>> getFarmerMillingSummary(
            @PathVariable Long farmerId) {

        FarmerMillingSummaryDTO summary = millingBatchService.getFarmerMillingSummary(farmerId);
        return ResponseEntity.ok(ApiResponse.success(HttpStatus.OK, "Farmer milling summary retrieved successfully", summary));
    }
}
