package com.ricemill.management.accounting.dto.report;

import java.math.BigDecimal;

/** DTO for Profit & Loss statement */
public class ProfitLossDTO {

    private BigDecimal totalIncome;
    private BigDecimal totalExpenses;
    private BigDecimal netProfit;
    private BigDecimal grossProfit;
    private BigDecimal operatingIncome;
    private BigDecimal operatingExpenses;

    public ProfitLossDTO() {}

    public ProfitLossDTO(BigDecimal totalIncome, BigDecimal totalExpenses,
                         BigDecimal netProfit, BigDecimal grossProfit,
                         BigDecimal operatingIncome, BigDecimal operatingExpenses) {
        this.totalIncome = totalIncome;
        this.totalExpenses = totalExpenses;
        this.netProfit = netProfit;
        this.grossProfit = grossProfit;
        this.operatingIncome = operatingIncome;
        this.operatingExpenses = operatingExpenses;
    }

    // Getters and setters
    public BigDecimal getTotalIncome() { return totalIncome; }
    public void setTotalIncome(BigDecimal totalIncome) { this.totalIncome = totalIncome; }

    public BigDecimal getTotalExpenses() { return totalExpenses; }
    public void setTotalExpenses(BigDecimal totalExpenses) { this.totalExpenses = totalExpenses; }

    public BigDecimal getNetProfit() { return netProfit; }
    public void setNetProfit(BigDecimal netProfit) { this.netProfit = netProfit; }

    public BigDecimal getGrossProfit() { return grossProfit; }
    public void setGrossProfit(BigDecimal grossProfit) { this.grossProfit = grossProfit; }

    public BigDecimal getOperatingIncome() { return operatingIncome; }
    public void setOperatingIncome(BigDecimal operatingIncome) { this.operatingIncome = operatingIncome; }

    public BigDecimal getOperatingExpenses() { return operatingExpenses; }
    public void setOperatingExpenses(BigDecimal operatingExpenses) { this.operatingExpenses = operatingExpenses; }
}