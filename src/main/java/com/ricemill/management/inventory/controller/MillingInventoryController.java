package com.ricemill.management.inventory.controller;

import com.ricemill.management.common.response.ApiResponse;
import com.ricemill.management.inventory.dto.response.MillingBatchInventoryResponseDTO;
import com.ricemill.management.inventory.service.MillingInventoryService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * HTTP adapter for the milling-to-inventory integration.
 *
 * <p>Posting is a separate, idempotent call rather than a side effect of creating a milling batch:
 * a batch can be recorded (or corrected) before the warehouse is ready, and repeating the POST
 * will never double the stock.</p>
 */
@RestController
@RequestMapping("/api/v1/inventory/milling-batches")
@RequiredArgsConstructor
@PreAuthorize("hasAnyRole('ADMIN', 'MANAGER', 'OPERATOR')")
public class MillingInventoryController {

    private final MillingInventoryService millingInventoryService;

    @PostMapping("/{millingBatchId}/post")
    public ResponseEntity<ApiResponse<MillingBatchInventoryResponseDTO>> postMillingBatchOutput(
            @PathVariable Long millingBatchId) {

        MillingBatchInventoryResponseDTO result =
                millingInventoryService.postMillingBatchOutput(millingBatchId);

        String message = result.isAlreadyPosted()
                ? "Milling batch output was already posted to inventory"
                : "Milling batch output posted to inventory successfully";

        return ResponseEntity.ok(ApiResponse.success(HttpStatus.OK, message, result));
    }
}
