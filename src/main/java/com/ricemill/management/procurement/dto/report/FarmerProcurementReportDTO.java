package com.ricemill.management.procurement.dto.report;

import java.math.BigDecimal;

/** DTO for farmer procurement report */
public class FarmerProcurementReportDTO {

    private Long farmerId;
    private String farmerName;
    private long procurementCount;
    private BigDecimal totalNetWeight;
    private BigDecimal totalAmount;
    private BigDecimal totalPaidAmount;
    private BigDecimal totalBalanceAmount;
    private String paymentStatus;

    public FarmerProcurementReportDTO() {}

    public FarmerProcurementReportDTO(Long farmerId, String farmerName, long procurementCount,
                                     BigDecimal totalNetWeight, BigDecimal totalAmount,
                                     BigDecimal totalPaidAmount, BigDecimal totalBalanceAmount, String paymentStatus) {
        this.farmerId = farmerId;
        this.farmerName = farmerName;
        this.procurementCount = procurementCount;
        this.totalNetWeight = totalNetWeight;
        this.totalAmount = totalAmount;
        this.totalPaidAmount = totalPaidAmount;
        this.totalBalanceAmount = totalBalanceAmount;
        this.paymentStatus = paymentStatus;
    }

    // Getters and setters
    public Long getFarmerId() { return farmerId; }
    public void setFarmerId(Long farmerId) { this.farmerId = farmerId; }

    public String getFarmerName() { return farmerName; }
    public void setFarmerName(String farmerName) { this.farmerName = farmerName; }

    public long getProcurementCount() { return procurementCount; }
    public void setProcurementCount(long procurementCount) { this.procurementCount = procurementCount; }

    public BigDecimal getTotalNetWeight() { return totalNetWeight; }
    public void setTotalNetWeight(BigDecimal totalNetWeight) { this.totalNetWeight = totalNetWeight; }

    public BigDecimal getTotalAmount() { return totalAmount; }
    public void setTotalAmount(BigDecimal totalAmount) { this.totalAmount = totalAmount; }

    public BigDecimal getTotalPaidAmount() { return totalPaidAmount; }
    public void setTotalPaidAmount(BigDecimal totalPaidAmount) { this.totalPaidAmount = totalPaidAmount; }

    public BigDecimal getTotalBalanceAmount() { return totalBalanceAmount; }
    public void setTotalBalanceAmount(BigDecimal totalBalanceAmount) { this.totalBalanceAmount = totalBalanceAmount; }

    public String getPaymentStatus() { return paymentStatus; }
    public void setPaymentStatus(String paymentStatus) { this.paymentStatus = paymentStatus; }
}