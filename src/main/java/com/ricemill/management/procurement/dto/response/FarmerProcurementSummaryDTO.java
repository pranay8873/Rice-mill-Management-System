package com.ricemill.management.procurement.dto.response;

import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.math.BigDecimal;

/**
 * Aggregated procurement figures for a single farmer, used by the summary endpoint.
 */
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class FarmerProcurementSummaryDTO {

    private Long farmerId;
    private String farmerName;
    private long totalProcurementCount;
    private BigDecimal totalNetWeight;
    private BigDecimal totalProcurementAmount;
    private BigDecimal totalPaidAmount;
    private BigDecimal totalBalanceAmount;
}
