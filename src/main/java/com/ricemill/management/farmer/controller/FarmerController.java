package com.ricemill.management.farmer.controller;

import com.ricemill.management.common.response.ApiResponse;
import com.ricemill.management.farmer.dto.request.FarmerRequestDTO;
import com.ricemill.management.farmer.dto.response.FarmerResponseDTO;
import com.ricemill.management.farmer.service.FarmerService;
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
 * HTTP adapter for farmer operations. It only translates HTTP requests/responses and delegates
 * all rules to {@link FarmerService}.
 */
@RestController
@RequestMapping("/api/v1/farmers")
@RequiredArgsConstructor
@PreAuthorize("isAuthenticated()")
public class FarmerController {

    private final FarmerService farmerService;

    @PostMapping
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER', 'OPERATOR')")
    public ResponseEntity<ApiResponse<FarmerResponseDTO>> registerFarmer(
            @Valid @RequestBody FarmerRequestDTO request) {

        FarmerResponseDTO farmer = farmerService.registerFarmer(request);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.success(HttpStatus.CREATED, "Farmer registered successfully", farmer));
    }

    @GetMapping("/{id}")
    public ResponseEntity<ApiResponse<FarmerResponseDTO>> getFarmerById(@PathVariable Long id) {
        FarmerResponseDTO farmer = farmerService.getFarmerById(id);
        return ResponseEntity.ok(ApiResponse.success(HttpStatus.OK, "Farmer retrieved successfully", farmer));
    }

    @GetMapping
    public ResponseEntity<ApiResponse<List<FarmerResponseDTO>>> getAllFarmers() {
        List<FarmerResponseDTO> farmers = farmerService.getAllFarmers();
        return ResponseEntity.ok(ApiResponse.success(HttpStatus.OK, "Farmers retrieved successfully", farmers));
    }

    @PutMapping("/{id}")
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER', 'OPERATOR')")
    public ResponseEntity<ApiResponse<FarmerResponseDTO>> updateFarmer(
            @PathVariable Long id,
            @Valid @RequestBody FarmerRequestDTO request) {

        FarmerResponseDTO farmer = farmerService.updateFarmer(id, request);
        return ResponseEntity.ok(ApiResponse.success(HttpStatus.OK, "Farmer updated successfully", farmer));
    }

    @PatchMapping("/{id}/deactivate")
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER', 'OPERATOR')")
    public ResponseEntity<ApiResponse<FarmerResponseDTO>> deactivateFarmer(@PathVariable Long id) {
        FarmerResponseDTO farmer = farmerService.deactivateFarmer(id);
        return ResponseEntity.ok(ApiResponse.success(HttpStatus.OK, "Farmer deactivated successfully", farmer));
    }

    @PatchMapping("/{id}/activate")
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER', 'OPERATOR')")
    public ResponseEntity<ApiResponse<FarmerResponseDTO>> activateFarmer(@PathVariable Long id) {
        try {
            FarmerResponseDTO farmer = farmerService.activateFarmer(id);
            return ResponseEntity.ok(ApiResponse.success(HttpStatus.OK, "Farmer reactivated successfully", farmer));
        } catch (IllegalStateException ex) {
            return ResponseEntity.status(HttpStatus.CONFLICT)
                    .body(ApiResponse.failure(HttpStatus.CONFLICT, ex.getMessage(), null));
        }
    }

    @GetMapping("/search")
    public ResponseEntity<ApiResponse<List<FarmerResponseDTO>>> searchFarmers(@RequestParam String name) {
        List<FarmerResponseDTO> farmers = farmerService.searchFarmersByName(name);
        return ResponseEntity.ok(ApiResponse.success(HttpStatus.OK, "Farmers search completed", farmers));
    }

    @GetMapping("/active")
    public ResponseEntity<ApiResponse<List<FarmerResponseDTO>>> getActiveFarmers() {
        List<FarmerResponseDTO> farmers = farmerService.getActiveFarmers();
        return ResponseEntity.ok(ApiResponse.success(HttpStatus.OK, "Active farmers retrieved successfully", farmers));
    }
}
