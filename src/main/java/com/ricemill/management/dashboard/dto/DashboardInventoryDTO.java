package com.ricemill.management.dashboard.dto;

import java.math.BigDecimal;

/** Inventory statistics for the dashboard. */
public class DashboardInventoryDTO {

    /** Total inventory items. */
    private Long totalItems;

    /** Available stock. */
    private BigDecimal availableStock;

    /** Low-stock items count. */
    private Long lowStockCount;

    /** Out-of-stock items count. */
    private Long outOfStockCount;

    /** Packaging inventory summary. */
    private String packagingSummary;

    /** Inventory category-wise summary. */
    private String categorySummary;

    public DashboardInventoryDTO() {
    }

    public Long getTotalItems() {
        return totalItems;
    }

    public void setTotalItems(Long totalItems) {
        this.totalItems = totalItems;
    }

    public BigDecimal getAvailableStock() {
        return availableStock;
    }

    public void setAvailableStock(BigDecimal availableStock) {
        this.availableStock = availableStock;
    }

    public Long getLowStockCount() {
        return lowStockCount;
    }

    public void setLowStockCount(Long lowStockCount) {
        this.lowStockCount = lowStockCount;
    }

    public Long getOutOfStockCount() {
        return outOfStockCount;
    }

    public void setOutOfStockCount(Long outOfStockCount) {
        this.outOfStockCount = outOfStockCount;
    }

    public String getPackagingSummary() {
        return packagingSummary;
    }

    public void setPackagingSummary(String packagingSummary) {
        this.packagingSummary = packagingSummary;
    }

    public String getCategorySummary() {
        return categorySummary;
    }

    public void setCategorySummary(String categorySummary) {
        this.categorySummary = categorySummary;
    }
}