package com.ricemill.management.dashboard.dto;

import java.math.BigDecimal;

/** Accounting statistics for the dashboard. */
public class DashboardAccountingDTO {

    /** Total income. */
    private BigDecimal totalIncome;

    /** Total expenses. */
    private BigDecimal totalExpenses;

    /** Net profit. */
    private BigDecimal netProfit;

    /** Cash account balance. */
    private BigDecimal cashBalance;

    /** Bank account balance. */
    private BigDecimal bankBalance;

    /** Receivables. */
    private BigDecimal receivables;

    /** Payables. */
    private BigDecimal payables;

    /** Posted journal entry count. */
    private Long postedEntryCount;

    public DashboardAccountingDTO() {
    }

    public BigDecimal getTotalIncome() {
        return totalIncome;
    }

    public void setTotalIncome(BigDecimal totalIncome) {
        this.totalIncome = totalIncome;
    }

    public BigDecimal getTotalExpenses() {
        return totalExpenses;
    }

    public void setTotalExpenses(BigDecimal totalExpenses) {
        this.totalExpenses = totalExpenses;
    }

    public BigDecimal getNetProfit() {
        return netProfit;
    }

    public void setNetProfit(BigDecimal netProfit) {
        this.netProfit = netProfit;
    }

    public BigDecimal getCashBalance() {
        return cashBalance;
    }

    public void setCashBalance(BigDecimal cashBalance) {
        this.cashBalance = cashBalance;
    }

    public BigDecimal getBankBalance() {
        return bankBalance;
    }

    public void setBankBalance(BigDecimal bankBalance) {
        this.bankBalance = bankBalance;
    }

    public BigDecimal getReceivables() {
        return receivables;
    }

    public void setReceivables(BigDecimal receivables) {
        this.receivables = receivables;
    }

    public BigDecimal getPayables() {
        return payables;
    }

    public void setPayables(BigDecimal payables) {
        this.payables = payables;
    }

    public Long getPostedEntryCount() {
        return postedEntryCount;
    }

    public void setPostedEntryCount(Long postedEntryCount) {
        this.postedEntryCount = postedEntryCount;
    }
}