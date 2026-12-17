package com.ricemill.management.inventory.dto.report;

import java.math.BigDecimal;

/** DTO for inventory summary report */
public class InventorySummaryDTO {

    private long totalItems;
    private long lowStockItemsCount;
    private BigDecimal totalStockValue;
    private BigDecimal totalMinimumStock;
    private BigDecimal totalMaximumStock;

    public InventorySummaryDTO() {}

    public InventorySummaryDTO(long totalItems, long lowStockItemsCount,
                               BigDecimal totalStockValue, BigDecimal totalMinimumStock,
                               BigDecimal totalMaximumStock) {
        this.totalItems = totalItems;
        this.lowStockItemsCount = lowStockItemsCount;
        this.totalStockValue = totalStockValue;
        this.totalMinimumStock = totalMinimumStock;
        this.totalMaximumStock = totalMaximumStock;
    }

    // Getters and setters
    public long getTotalItems() { return totalItems; }
    public void setTotalItems(long totalItems) { this.totalItems = totalItems; }

    public long getLowStockItemsCount() { return lowStockItemsCount; }
    public void setLowStockItemsCount(long lowStockItemsCount) { this.lowStockItemsCount = lowStockItemsCount; }

    public BigDecimal getTotalStockValue() { return totalStockValue; }
    public void setTotalStockValue(BigDecimal totalStockValue) { this.totalStockValue = totalStockValue; }

    public BigDecimal getTotalMinimumStock() { return totalMinimumStock; }
    public void setTotalMinimumStock(BigDecimal totalMinimumStock) { this.totalMinimumStock = totalMinimumStock; }

    public BigDecimal getTotalMaximumStock() { return totalMaximumStock; }
    public void setTotalMaximumStock(BigDecimal totalMaximumStock) { this.totalMaximumStock = totalMaximumStock; }
}