package com.ricemill.management.sales.dto.report;

import java.math.BigDecimal;

/** DTO for sales summary report */
public class SalesSummaryDTO {

    private long totalOrders;
    private long confirmedOrders;
    private long completedOrders;
    private long cancelledOrders;
    private BigDecimal totalSalesAmount;
    private BigDecimal totalPaidAmount;
    private BigDecimal totalOutstandingAmount;
    private long partiallyPaidOrders;

    public SalesSummaryDTO() {}

    public SalesSummaryDTO(long totalOrders, long confirmedOrders, long completedOrders,
                           long cancelledOrders, BigDecimal totalSalesAmount,
                           BigDecimal totalPaidAmount, BigDecimal totalOutstandingAmount,
                           long partiallyPaidOrders) {
        this.totalOrders = totalOrders;
        this.confirmedOrders = confirmedOrders;
        this.completedOrders = completedOrders;
        this.cancelledOrders = cancelledOrders;
        this.totalSalesAmount = totalSalesAmount;
        this.totalPaidAmount = totalPaidAmount;
        this.totalOutstandingAmount = totalOutstandingAmount;
        this.partiallyPaidOrders = partiallyPaidOrders;
    }

    // Getters and setters
    public long getTotalOrders() { return totalOrders; }
    public void setTotalOrders(long totalOrders) { this.totalOrders = totalOrders; }

    public long getConfirmedOrders() { return confirmedOrders; }
    public void setConfirmedOrders(long confirmedOrders) { this.confirmedOrders = confirmedOrders; }

    public long getCompletedOrders() { return completedOrders; }
    public void setCompletedOrders(long completedOrders) { this.completedOrders = completedOrders; }

    public long getCancelledOrders() { return cancelledOrders; }
    public void setCancelledOrders(long cancelledOrders) { this.cancelledOrders = cancelledOrders; }

    public BigDecimal getTotalSalesAmount() { return totalSalesAmount; }
    public void setTotalSalesAmount(BigDecimal totalSalesAmount) { this.totalSalesAmount = totalSalesAmount; }

    public BigDecimal getTotalPaidAmount() { return totalPaidAmount; }
    public void setTotalPaidAmount(BigDecimal totalPaidAmount) { this.totalPaidAmount = totalPaidAmount; }

    public BigDecimal getTotalOutstandingAmount() { return totalOutstandingAmount; }
    public void setTotalOutstandingAmount(BigDecimal totalOutstandingAmount) { this.totalOutstandingAmount = totalOutstandingAmount; }

    public long getPartiallyPaidOrders() { return partiallyPaidOrders; }
    public void setPartiallyPaidOrders(long partiallyPaidOrders) { this.partiallyPaidOrders = partiallyPaidOrders; }
}