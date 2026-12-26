package com.ricemill.management.farmer.controller;

import com.ricemill.management.common.response.ApiResponse;
import com.ricemill.management.farmer.dto.response.FarmerResponseDTO;
import com.ricemill.management.farmer.entity.Farmer;
import com.ricemill.management.farmer.service.FarmerService;
import com.ricemill.management.milling.dto.response.FarmerMillingSummaryDTO;
import com.ricemill.management.milling.dto.response.MillingBatchResponseDTO;
import com.ricemill.management.milling.service.MillingBatchService;
import com.ricemill.management.procurement.dto.response.FarmerProcurementSummaryDTO;
import com.ricemill.management.procurement.dto.response.ProcurementResponseDTO;
import com.ricemill.management.procurement.enums.PaymentStatus;
import com.ricemill.management.procurement.service.ProcurementService;
import com.ricemill.management.security.service.UserPrincipal;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Self-service endpoints exclusively for authenticated {@code FARMER} users.
 *
 * <p>Ownership is strictly derived from the authenticated user's linked {@link Farmer} entity;
 * no endpoint accepts a {@code farmerId} parameter from the client.
 */
@RestController
@RequestMapping("/api/v1/farmer-portal")
@RequiredArgsConstructor
@PreAuthorize("hasRole('FARMER')")
public class FarmerPortalController {

    private final FarmerService farmerService;
    private final ProcurementService procurementService;
    private final MillingBatchService millingBatchService;

    private Long resolveOwnedFarmerId(Authentication authentication) {
        if (authentication == null || !(authentication.getPrincipal() instanceof UserPrincipal principal)) {
            throw new AccessDeniedException("Access denied");
        }
        Farmer linked = principal.getUser().getFarmer();
        if (linked == null || linked.getId() == null) {
            throw new AccessDeniedException("No farmer profile is linked to this account");
        }
        return linked.getId();
    }

    @GetMapping("/profile")
    public ResponseEntity<ApiResponse<FarmerResponseDTO>> getOwnProfile(Authentication authentication) {
        Long farmerId = resolveOwnedFarmerId(authentication);
        FarmerResponseDTO profile = farmerService.getFarmerById(farmerId);
        return ResponseEntity.ok(ApiResponse.success(HttpStatus.OK, "Farmer profile retrieved", profile));
    }

    @GetMapping("/overview")
    public ResponseEntity<ApiResponse<Map<String, Object>>> getOwnOverview(Authentication authentication) {
        Long farmerId = resolveOwnedFarmerId(authentication);
        FarmerProcurementSummaryDTO procurementSummary = procurementService.getFarmerProcurementSummary(farmerId);
        FarmerMillingSummaryDTO millingSummary = millingBatchService.getFarmerMillingSummary(farmerId);

        Map<String, Object> overview = new LinkedHashMap<>();
        overview.put("procurementSummary", procurementSummary);
        overview.put("millingSummary", millingSummary);
        overview.put("unsupportedMetrics", List.of(
                "Total bags supplied and loose quantity are not recorded in the current procurement schema (weights are tracked in kg).",
                "Individual payment transaction method and reference numbers are not yet stored in a separate payment ledger; per-record paid/balance totals are shown."
        ));

        return ResponseEntity.ok(ApiResponse.success(HttpStatus.OK, "Farmer overview retrieved", overview));
    }

    @GetMapping("/procurements")
    public ResponseEntity<ApiResponse<List<ProcurementResponseDTO>>> getOwnProcurements(
            Authentication authentication) {
        Long farmerId = resolveOwnedFarmerId(authentication);
        List<ProcurementResponseDTO> list = procurementService.getProcurementsByFarmer(farmerId);
        return ResponseEntity.ok(ApiResponse.success(HttpStatus.OK, "Farmer procurements retrieved", list));
    }

    @GetMapping("/milling-batches")
    public ResponseEntity<ApiResponse<List<MillingBatchResponseDTO>>> getOwnMillingBatches(
            Authentication authentication) {
        Long farmerId = resolveOwnedFarmerId(authentication);
        List<MillingBatchResponseDTO> list = millingBatchService.getMillingBatchesByFarmer(farmerId);
        return ResponseEntity.ok(ApiResponse.success(HttpStatus.OK, "Farmer milling batches retrieved", list));
    }

    @GetMapping("/payments")
    public ResponseEntity<ApiResponse<List<Map<String, Object>>>> getOwnPaymentSummaries(
            Authentication authentication) {
        Long farmerId = resolveOwnedFarmerId(authentication);
        List<ProcurementResponseDTO> procurements = procurementService.getProcurementsByFarmer(farmerId);
        List<MillingBatchResponseDTO> batches = millingBatchService.getMillingBatchesByFarmer(farmerId);

        List<Map<String, Object>> items = new ArrayList<>();
        for (ProcurementResponseDTO p : procurements) {
            Map<String, Object> row = new LinkedHashMap<>();
            row.put("referenceCode", p.getProcurementCode());
            row.put("sourceType", "PROCUREMENT");
            row.put("date", p.getProcurementDate());
            row.put("totalAmount", p.getTotalAmount() != null ? p.getTotalAmount() : BigDecimal.ZERO);
            row.put("paidAmount", p.getPaidAmount() != null ? p.getPaidAmount() : BigDecimal.ZERO);
            row.put("balanceAmount", p.getBalanceAmount() != null ? p.getBalanceAmount() : BigDecimal.ZERO);
            row.put("paymentStatus", p.getPaymentStatus() != null ? p.getPaymentStatus().name() : PaymentStatus.UNPAID.name());
            items.add(row);
        }

        for (MillingBatchResponseDTO b : batches) {
            if (b.getTotalMillingCharge() != null && b.getTotalMillingCharge().compareTo(BigDecimal.ZERO) > 0) {
                Map<String, Object> row = new LinkedHashMap<>();
                row.put("referenceCode", b.getBatchCode());
                row.put("sourceType", "MILLING");
                row.put("date", b.getMillingDate());
                row.put("totalAmount", b.getTotalMillingCharge());
                row.put("paidAmount", b.getPaidAmount() != null ? b.getPaidAmount() : BigDecimal.ZERO);
                row.put("balanceAmount", b.getBalanceAmount() != null ? b.getBalanceAmount() : BigDecimal.ZERO);
                row.put("paymentStatus", b.getPaymentStatus() != null ? b.getPaymentStatus().name() : PaymentStatus.UNPAID.name());
                items.add(row);
            }
        }

        items.sort(Comparator.comparing(
                m -> (LocalDate) m.get("date"),
                Comparator.nullsLast(Comparator.reverseOrder())
        ));

        return ResponseEntity.ok(ApiResponse.success(HttpStatus.OK, "Farmer payment summaries retrieved", items));
    }
}
