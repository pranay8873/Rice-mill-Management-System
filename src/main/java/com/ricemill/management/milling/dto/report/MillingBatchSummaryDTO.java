package com.ricemill.management.milling.dto.report;

import com.ricemill.management.milling.entity.MillingBatch;
import com.ricemill.management.milling.enums.MillingType;
import com.ricemill.management.milling.enums.OwnershipType;
import java.math.BigDecimal;
import java.time.LocalDate;

/** DTO for milling batch summary report */
public class MillingBatchSummaryDTO {

    private Long id;
    private String batchCode;
    private LocalDate millingDate;
    private MillingType millingType;
    private OwnershipType ownershipType;
    private String farmerName;
    private String paddyVariety;
    private BigDecimal inputPaddyWeight;
    private BigDecimal headRiceWeight;
    private BigDecimal brokenRiceWeight;
    private BigDecimal branWeight;
    private BigDecimal huskWeight;
    private BigDecimal totalOutputWeight;
    private BigDecimal processingLossWeight;
    private BigDecimal totalMillingCharge;
    private BigDecimal paidAmount;
    private BigDecimal balanceAmount;
    private String paymentStatus;

    // Constructors, getters, setters
    public MillingBatchSummaryDTO() {}

    public MillingBatchSummaryDTO(MillingBatch batch, String farmerName) {
        this.id = batch.getId();
        this.batchCode = batch.getBatchCode();
        this.millingDate = batch.getMillingDate();
        this.millingType = batch.getMillingType();
        this.ownershipType = batch.getOwnershipType();
        this.farmerName = farmerName;
        this.paddyVariety = batch.getPaddyVariety();
        this.inputPaddyWeight = batch.getInputPaddyWeight();
        this.headRiceWeight = batch.getHeadRiceWeight();
        this.brokenRiceWeight = batch.getBrokenRiceWeight();
        this.branWeight = batch.getBranWeight();
        this.huskWeight = batch.getHuskWeight();
        this.totalOutputWeight = batch.getTotalOutputWeight();
        this.processingLossWeight = batch.getProcessingLossWeight();
        this.totalMillingCharge = batch.getTotalMillingCharge();
        this.paidAmount = batch.getPaidAmount();
        this.balanceAmount = batch.getBalanceAmount();
        this.paymentStatus = batch.getPaymentStatus().name();
    }

    // Getters and setters
    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public String getBatchCode() { return batchCode; }
    public void setBatchCode(String batchCode) { this.batchCode = batchCode; }

    public LocalDate getMillingDate() { return millingDate; }
    public void setMillingDate(LocalDate millingDate) { this.millingDate = millingDate; }

    public MillingType getMillingType() { return millingType; }
    public void setMillingType(MillingType millingType) { this.millingType = millingType; }

    public OwnershipType getOwnershipType() { return ownershipType; }
    public void setOwnershipType(OwnershipType ownershipType) { this.ownershipType = ownershipType; }

    public String getFarmerName() { return farmerName; }
    public void setFarmerName(String farmerName) { this.farmerName = farmerName; }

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

    public BigDecimal getTotalMillingCharge() { return totalMillingCharge; }
    public void setTotalMillingCharge(BigDecimal totalMillingCharge) { this.totalMillingCharge = totalMillingCharge; }

    public BigDecimal getPaidAmount() { return paidAmount; }
    public void setPaidAmount(BigDecimal paidAmount) { this.paidAmount = paidAmount; }

    public BigDecimal getBalanceAmount() { return balanceAmount; }
    public void setBalanceAmount(BigDecimal balanceAmount) { this.balanceAmount = balanceAmount; }

    public String getPaymentStatus() { return paymentStatus; }
    public void setPaymentStatus(String paymentStatus) { this.paymentStatus = paymentStatus; }
}