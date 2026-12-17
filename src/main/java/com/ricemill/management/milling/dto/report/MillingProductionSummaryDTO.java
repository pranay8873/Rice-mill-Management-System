package com.ricemill.management.milling.dto.report;

import java.math.BigDecimal;

/** DTO for milling production summary report */
public class MillingProductionSummaryDTO {

    private BigDecimal totalInputPaddyWeight;
    private BigDecimal totalHeadRiceWeight;
    private BigDecimal totalBrokenRiceWeight;
    private BigDecimal totalBranWeight;
    private BigDecimal totalHuskWeight;
    private BigDecimal totalOutputWeight;
    private BigDecimal totalProcessingLossWeight;
    private BigDecimal millingRecoveryPercentage;
    private long batchCount;

    public MillingProductionSummaryDTO() {}

    public MillingProductionSummaryDTO(BigDecimal totalInputPaddyWeight, BigDecimal totalHeadRiceWeight,
                                     BigDecimal totalBrokenRiceWeight, BigDecimal totalBranWeight,
                                     BigDecimal totalHuskWeight, BigDecimal totalOutputWeight,
                                     BigDecimal totalProcessingLossWeight, BigDecimal millingRecoveryPercentage,
                                     long batchCount) {
        this.totalInputPaddyWeight = totalInputPaddyWeight;
        this.totalHeadRiceWeight = totalHeadRiceWeight;
        this.totalBrokenRiceWeight = totalBrokenRiceWeight;
        this.totalBranWeight = totalBranWeight;
        this.totalHuskWeight = totalHuskWeight;
        this.totalOutputWeight = totalOutputWeight;
        this.totalProcessingLossWeight = totalProcessingLossWeight;
        this.millingRecoveryPercentage = millingRecoveryPercentage;
        this.batchCount = batchCount;
    }

    // Getters and setters
    public BigDecimal getTotalInputPaddyWeight() { return totalInputPaddyWeight; }
    public void setTotalInputPaddyWeight(BigDecimal totalInputPaddyWeight) { this.totalInputPaddyWeight = totalInputPaddyWeight; }

    public BigDecimal getTotalHeadRiceWeight() { return totalHeadRiceWeight; }
    public void setTotalHeadRiceWeight(BigDecimal totalHeadRiceWeight) { this.totalHeadRiceWeight = totalHeadRiceWeight; }

    public BigDecimal getTotalBrokenRiceWeight() { return totalBrokenRiceWeight; }
    public void setTotalBrokenRiceWeight(BigDecimal totalBrokenRiceWeight) { this.totalBrokenRiceWeight = totalBrokenRiceWeight; }

    public BigDecimal getTotalBranWeight() { return totalBranWeight; }
    public void setTotalBranWeight(BigDecimal totalBranWeight) { this.totalBranWeight = totalBranWeight; }

    public BigDecimal getTotalHuskWeight() { return totalHuskWeight; }
    public void setTotalHuskWeight(BigDecimal totalHuskWeight) { this.totalHuskWeight = totalHuskWeight; }

    public BigDecimal getTotalOutputWeight() { return totalOutputWeight; }
    public void setTotalOutputWeight(BigDecimal totalOutputWeight) { this.totalOutputWeight = totalOutputWeight; }

    public BigDecimal getTotalProcessingLossWeight() { return totalProcessingLossWeight; }
    public void setTotalProcessingLossWeight(BigDecimal totalProcessingLossWeight) { this.totalProcessingLossWeight = totalProcessingLossWeight; }

    public BigDecimal getMillingRecoveryPercentage() { return millingRecoveryPercentage; }
    public void setMillingRecoveryPercentage(BigDecimal millingRecoveryPercentage) { this.millingRecoveryPercentage = millingRecoveryPercentage; }

    public long getBatchCount() { return batchCount; }
    public void setBatchCount(long batchCount) { this.batchCount = batchCount; }
}