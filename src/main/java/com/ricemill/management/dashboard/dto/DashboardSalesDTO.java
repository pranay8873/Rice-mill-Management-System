package com.ricemill.management.dashboard.dto;

import java.math.BigDecimal;

/** Sales statistics for the dashboard. */
public class DashboardSalesDTO {

    /** Total sales count. */
    private Long totalSalesCount;

    /** Total sales amount. */
    private BigDecimal totalSalesAmount;

    /** Total amount received. */
    private BigDecimal totalAmountReceived;

    /** Outstanding customer payments. */
    private BigDecimal totalOutstandingPayments;

    /** Sales grouped by date. */
    private String salesByDate;

    /** Sales grouped by customer. */
    private String salesByCustomer;

    /** Sales status-wise summary. */
    private String statusSummary;

    public DashboardSalesDTO() {
    }

    public Long getTotalSalesCount() {
        return totalSalesCount;
    }

    public void setTotalSalesCount(Long totalSalesCount) {
        this.totalSalesCount = totalSalesCount;
    }

    public BigDecimal getTotalSalesAmount() {
        return totalSalesAmount;
    }

    public void setTotalSalesAmount(BigDecimal totalSalesAmount) {
        this.totalSalesAmount = totalSalesAmount;
    }

    public BigDecimal getTotalAmountReceived() {
        return totalAmountReceived;
    }

    public void setTotalAmountReceived(BigDecimal totalAmountReceived) {
        this.totalAmountReceived = totalAmountReceived;
    }

    public BigDecimal getTotalOutstandingPayments() {
        return totalOutstandingPayments;
    }

    public void setTotalOutstandingPayments(BigDecimal totalOutstandingPayments) {
        this.totalOutstandingPayments = totalOutstandingPayments;
    }

    public String getSalesByDate() {
        return salesByDate;
    }

    public void setSalesByDate(String salesByDate) {
        this.salesByDate = salesByDate;
    }

    public String getSalesByCustomer() {
        return salesByCustomer;
    }

    public void setSalesByCustomer(String salesByCustomer) {
        this.salesByCustomer = salesByCustomer;
    }

    public String getStatusSummary() {
        return statusSummary;
    }

    public void setStatusSummary(String statusSummary) {
        this.statusSummary = statusSummary;
    }
}