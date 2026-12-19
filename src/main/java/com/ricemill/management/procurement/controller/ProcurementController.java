package com.ricemill.management.procurement.controller;

import com.ricemill.management.common.response.ApiResponse;
import com.ricemill.management.procurement.dto.request.ProcurementRequestDTO;
import com.ricemill.management.procurement.dto.response.FarmerProcurementSummaryDTO;
import com.ricemill.management.procurement.dto.response.ProcurementResponseDTO;
import com.ricemill.management.procurement.service.ProcurementService;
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
 * HTTP adapter for procurement operations. It translates requests and responses only; every
 * calculation and rule lives in {@link ProcurementService}.
 */
@RestController
@RequestMapping("/api/v1/procurements")
@RequiredArgsConstructor
@PreAuthorize("isAuthenticated()")
public class ProcurementController {

    private final ProcurementService procurementService;

    @PostMapping
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER', 'OPERATOR')")
    public ResponseEntity<ApiResponse<ProcurementResponseDTO>> createProcurement(
            @Valid @RequestBody ProcurementRequestDTO request) {

        ProcurementResponseDTO procurement = procurementService.createProcurement(request);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.success(HttpStatus.CREATED, "Procurement recorded successfully", procurement));
    }

    @GetMapping("/{id}")
    public ResponseEntity<ApiResponse<ProcurementResponseDTO>> getProcurementById(@PathVariable Long id) {
        ProcurementResponseDTO procurement = procurementService.getProcurementById(id);
        return ResponseEntity.ok(ApiResponse.success(HttpStatus.OK, "Procurement retrieved successfully", procurement));
    }

    @GetMapping
    public ResponseEntity<ApiResponse<List<ProcurementResponseDTO>>> getAllProcurements() {
        List<ProcurementResponseDTO> procurements = procurementService.getAllProcurements();
        return ResponseEntity.ok(ApiResponse.success(HttpStatus.OK, "Procurements retrieved successfully", procurements));
    }

    @PutMapping("/{id}")
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER', 'OPERATOR')")
    public ResponseEntity<ApiResponse<ProcurementResponseDTO>> updateProcurement(
            @PathVariable Long id,
            @Valid @RequestBody ProcurementRequestDTO request) {

        ProcurementResponseDTO procurement = procurementService.updateProcurement(id, request);
        return ResponseEntity.ok(ApiResponse.success(HttpStatus.OK, "Procurement updated successfully", procurement));
    }

    @PatchMapping("/{id}/deactivate")
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER', 'OPERATOR')")
    public ResponseEntity<ApiResponse<ProcurementResponseDTO>> deactivateProcurement(@PathVariable Long id) {
        ProcurementResponseDTO procurement = procurementService.deactivateProcurement(id);
        return ResponseEntity.ok(ApiResponse.success(HttpStatus.OK, "Procurement deactivated successfully", procurement));
    }

    @GetMapping("/farmer/{farmerId}")
    public ResponseEntity<ApiResponse<List<ProcurementResponseDTO>>> getProcurementsByFarmer(
            @PathVariable Long farmerId) {

        List<ProcurementResponseDTO> procurements = procurementService.getProcurementsByFarmer(farmerId);
        return ResponseEntity.ok(ApiResponse.success(HttpStatus.OK, "Farmer procurements retrieved successfully", procurements));
    }

    @GetMapping("/date-range")
    public ResponseEntity<ApiResponse<List<ProcurementResponseDTO>>> getProcurementsBetweenDates(
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate startDate,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate endDate) {

        List<ProcurementResponseDTO> procurements = procurementService.getProcurementsBetweenDates(startDate, endDate);
        return ResponseEntity.ok(ApiResponse.success(HttpStatus.OK, "Procurements retrieved for date range", procurements));
    }

    @GetMapping("/search")
    public ResponseEntity<ApiResponse<List<ProcurementResponseDTO>>> searchByFarmerName(
            @RequestParam String farmerName) {

        List<ProcurementResponseDTO> procurements = procurementService.searchByFarmerName(farmerName);
        return ResponseEntity.ok(ApiResponse.success(HttpStatus.OK, "Procurement search completed", procurements));
    }

    @GetMapping("/farmer/{farmerId}/summary")
    public ResponseEntity<ApiResponse<FarmerProcurementSummaryDTO>> getFarmerProcurementSummary(
            @PathVariable Long farmerId) {

        FarmerProcurementSummaryDTO summary = procurementService.getFarmerProcurementSummary(farmerId);
        return ResponseEntity.ok(ApiResponse.success(HttpStatus.OK, "Farmer procurement summary retrieved successfully", summary));
    }
}
