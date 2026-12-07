package com.ricemill.management.milling.dto.response;

import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.math.BigDecimal;

/**
 * Aggregated milling figures for a single farmer, used by the summary endpoint.
 */
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class FarmerMillingSummaryDTO {

    private Long farmerId;
    private String farmerName;
    private long totalBatchCount;
    private BigDecimal totalInputPaddyWeight;
    private BigDecimal totalOutputWeight;
    private BigDecimal totalMillingCharge;
    private BigDecimal totalPaidAmount;
    private BigDecimal totalBalanceAmount;
}
