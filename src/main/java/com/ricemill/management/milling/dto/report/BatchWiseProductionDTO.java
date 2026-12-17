package com.ricemill.management.milling.dto.report;

import java.math.BigDecimal;
import java.time.LocalDate;

/** DTO for batch-wise production report */
public class BatchWiseProductionDTO {

    private Long id;
    private String batchCode;
    private LocalDate millingDate;
    private String paddyVariety;
    private BigDecimal inputPaddyWeight;
    private BigDecimal headRiceWeight;
    private BigDecimal brokenRiceWeight;
    private BigDecimal branWeight;
    private BigDecimal huskWeight;
    private BigDecimal totalOutputWeight;
    private BigDecimal processingLossWeight;
    private BigDecimal millingChargePerKg;
    private BigDecimal totalMillingCharge;
    private String farmerName;
    private String ownershipType;

    public BatchWiseProductionDTO() {}

    public BatchWiseProductionDTO(Long id, String batchCode, LocalDate millingDate, String paddyVariety,
                                  BigDecimal inputPaddyWeight, BigDecimal headRiceWeight,
                                  BigDecimal brokenRiceWeight, BigDecimal branWeight,
                                  BigDecimal huskWeight, BigDecimal totalOutputWeight,
                                  BigDecimal processingLossWeight, BigDecimal millingChargePerKg,
                                  BigDecimal totalMillingCharge, String farmerName, String ownershipType) {
        this.id = id;
        this.batchCode = batchCode;
        this.millingDate = millingDate;
        this.paddyVariety = paddyVariety;
        this.inputPaddyWeight = inputPaddyWeight;
        this.headRiceWeight = headRiceWeight;
        this.brokenRiceWeight = brokenRiceWeight;
        this.branWeight = branWeight;
        this.huskWeight = huskWeight;
        this.totalOutputWeight = totalOutputWeight;
        this.processingLossWeight = processingLossWeight;
        this.millingChargePerKg = millingChargePerKg;
        this.totalMillingCharge = totalMillingCharge;
        this.farmerName = farmerName;
        this.ownershipType = ownershipType;
    }

    // Getters and setters
    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public String getBatchCode() { return batchCode; }
    public void setBatchCode(String batchCode) { this.batchCode = batchCode; }

    public LocalDate getMillingDate() { return millingDate; }
    public void setMillingDate(LocalDate millingDate) { this.millingDate = millingDate; }

    public String getPaddyVariety() { return paddyVariety; }
    public void setPaddyVariety(String paddyVariety) { this.paddyVariety = paddyVariety; }

    public BigDecimal getInputPaddyWeight() { return inputPaddyWeight; }
    public void setInputPaddyWeight(BigDecimal inputPaddyWeight) { this.inputPaddyWeight = inputPaddyWeight; }

    public BigDecimal getHeadRiceWeight() { return headRiceWeight; }
    public void setHeadRiceWeight(BigDecimal headRiceWeight) { this.headRiceWeight = headRiceWeight; }

    public BigDecimal getBrokenRiceWeight() { return brokenRiceWeight; }
    public void setBrokenRiceWeight(BigDecimal brokenRiceWeight) { this.brokenRiceWeight = brokenRiceWeight; }

    public BigDecimal getBranWeight() { return branWeight; }
    public void setBranWeight(BigDecimal branWeight) { this.branWeight = branWeight; }

    public BigDecimal getHuskWeight() { return huskWeight; }
    public void setHuskWeight(BigDecimal huskWeight) { this.huskWeight = huskWeight; }

    public BigDecimal getTotalOutputWeight() { return totalOutputWeight; }
    public void setTotalOutputWeight(BigDecimal totalOutputWeight) { this.totalOutputWeight = totalOutputWeight; }

    public BigDecimal getProcessingLossWeight() { return processingLossWeight; }
    public void setProcessingLossWeight(BigDecimal processingLossWeight) { this.processingLossWeight = processingLossWeight; }

    public BigDecimal getMillingChargePerKg() { return millingChargePerKg; }
    public void setMillingChargePerKg(BigDecimal millingChargePerKg) { this.millingChargePerKg = millingChargePerKg; }

    public BigDecimal getTotalMillingCharge() { return totalMillingCharge; }
    public void setTotalMillingCharge(BigDecimal totalMillingCharge) { this.totalMillingCharge = totalMillingCharge; }

    public String getFarmerName() { return farmerName; }
    public void setFarmerName(String farmerName) { this.farmerName = farmerName; }

    public String getOwnershipType() { return ownershipType; }
    public void setOwnershipType(String ownershipType) { this.ownershipType = ownershipType; }
}