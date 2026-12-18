package com.ricemill.management.dashboard.dto;

import java.math.BigDecimal;

/** Milling statistics for the dashboard. */
public class DashboardMillingDTO {

    /** Total milling operations. */
    private Long totalOperations;

    /** Total paddy quantity processed. */
    private BigDecimal totalPaddyProcessed;

    /** Total rice output. */
    private BigDecimal totalRiceOutput;

    /** Total by-product output. */
    private BigDecimal totalByProductOutput;

    /** Milling efficiency or recovery percentage. */
    private BigDecimal millingEfficiency;

    /** Milling status-wise summary. */
    private String statusSummary;

    public DashboardMillingDTO() {
    }

    public Long getTotalOperations() {
        return totalOperations;
    }

    public void setTotalOperations(Long totalOperations) {
        this.totalOperations = totalOperations;
    }

    public BigDecimal getTotalPaddyProcessed() {
        return totalPaddyProcessed;
    }

    public void setTotalPaddyProcessed(BigDecimal totalPaddyProcessed) {
        this.totalPaddyProcessed = totalPaddyProcessed;
    }

    public BigDecimal getTotalRiceOutput() {
        return totalRiceOutput;
    }

    public void setTotalRiceOutput(BigDecimal totalRiceOutput) {
        this.totalRiceOutput = totalRiceOutput;
    }

    public BigDecimal getTotalByProductOutput() {
        return totalByProductOutput;
    }

    public void setTotalByProductOutput(BigDecimal totalByProductOutput) {
        this.totalByProductOutput = totalByProductOutput;
    }

    public BigDecimal getMillingEfficiency() {
        return millingEfficiency;
    }

    public void setMillingEfficiency(BigDecimal millingEfficiency) {
        this.millingEfficiency = millingEfficiency;
    }

    public String getStatusSummary() {
        return statusSummary;
    }

    public void setStatusSummary(String statusSummary) {
        this.statusSummary = statusSummary;
    }
}