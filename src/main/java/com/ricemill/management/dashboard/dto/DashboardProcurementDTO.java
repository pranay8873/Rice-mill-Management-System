package com.ricemill.management.dashboard.dto;

import java.math.BigDecimal;

/** Procurement statistics for the dashboard. */
public class DashboardProcurementDTO {

    /** Total procurement quantity. */
    private BigDecimal totalQuantity;

    /** Total procurement amount. */
    private BigDecimal totalAmount;

    /** Total paid amount. */
    private BigDecimal totalPaidAmount;

    /** Total outstanding farmer payments. */
    private BigDecimal totalOutstanding;

    /** Procurement count. */
    private Long procurementCount;

    /** Paddy variety-wise procurement summary. */
    private String paddyVarietySummary;

    public DashboardProcurementDTO() {
    }

    public BigDecimal getTotalQuantity() {
        return totalQuantity;
    }

    public void setTotalQuantity(BigDecimal totalQuantity) {
        this.totalQuantity = totalQuantity;
    }

    public BigDecimal getTotalAmount() {
        return totalAmount;
    }

    public void setTotalAmount(BigDecimal totalAmount) {
        this.totalAmount = totalAmount;
    }

    public BigDecimal getTotalPaidAmount() {
        return totalPaidAmount;
    }

    public void setTotalPaidAmount(BigDecimal totalPaidAmount) {
        this.totalPaidAmount = totalPaidAmount;
    }

    public BigDecimal getTotalOutstanding() {
        return totalOutstanding;
    }

    public void setTotalOutstanding(BigDecimal totalOutstanding) {
        this.totalOutstanding = totalOutstanding;
    }

    public Long getProcurementCount() {
        return procurementCount;
    }

    public void setProcurementCount(Long procurementCount) {
        this.procurementCount = procurementCount;
    }

    public String getPaddyVarietySummary() {
        return paddyVarietySummary;
    }

    public void setPaddyVarietySummary(String paddyVarietySummary) {
        this.paddyVarietySummary = paddyVarietySummary;
    }
}