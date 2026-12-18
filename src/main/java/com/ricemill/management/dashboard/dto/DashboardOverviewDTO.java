package com.ricemill.management.dashboard.dto;

import java.math.BigDecimal;

/** General overview statistics for the dashboard. */
public class DashboardOverviewDTO {

    /** Total registered farmers. */
    private Long totalFarmers;

    /** Total active farmers. */
    private Long activeFarmers;

    /** Total procurements. */
    private Long totalProcurements;

    /** Total procurement quantity. */
    private BigDecimal totalProcurementQuantity;

    /** Total procurement value. */
    private BigDecimal totalProcurementValue;

    /** Total registered customers. */
    private Long totalCustomers;

    /** Total sales. */
    private Long totalSales;

    /** Total sales revenue. */
    private BigDecimal totalSalesRevenue;

    /** Total inventory items. */
    private Long totalInventoryItems;

    /** Total available inventory quantity. */
    private BigDecimal totalAvailableStock;

    /** Total milling records. */
    private Long totalMillingRecords;

    /** Total milling quantity processed. */
    private BigDecimal totalMillingQuantity;

    public DashboardOverviewDTO() {
    }

    public Long getTotalFarmers() {
        return totalFarmers;
    }

    public void setTotalFarmers(Long totalFarmers) {
        this.totalFarmers = totalFarmers;
    }

    public Long getActiveFarmers() {
        return activeFarmers;
    }

    public void setActiveFarmers(Long activeFarmers) {
        this.activeFarmers = activeFarmers;
    }

    public Long getTotalProcurements() {
        return totalProcurements;
    }

    public void setTotalProcurements(Long totalProcurements) {
        this.totalProcurements = totalProcurements;
    }

    public BigDecimal getTotalProcurementQuantity() {
        return totalProcurementQuantity;
    }

    public void setTotalProcurementQuantity(BigDecimal totalProcurementQuantity) {
        this.totalProcurementQuantity = totalProcurementQuantity;
    }

    public BigDecimal getTotalProcurementValue() {
        return totalProcurementValue;
    }

    public void setTotalProcurementValue(BigDecimal totalProcurementValue) {
        this.totalProcurementValue = totalProcurementValue;
    }

    public Long getTotalCustomers() {
        return totalCustomers;
    }

    public void setTotalCustomers(Long totalCustomers) {
        this.totalCustomers = totalCustomers;
    }

    public Long getTotalSales() {
        return totalSales;
    }

    public void setTotalSales(Long totalSales) {
        this.totalSales = totalSales;
    }

    public BigDecimal getTotalSalesRevenue() {
        return totalSalesRevenue;
    }

    public void setTotalSalesRevenue(BigDecimal totalSalesRevenue) {
        this.totalSalesRevenue = totalSalesRevenue;
    }

    public Long getTotalInventoryItems() {
        return totalInventoryItems;
    }

    public void setTotalInventoryItems(Long totalInventoryItems) {
        this.totalInventoryItems = totalInventoryItems;
    }

    public BigDecimal getTotalAvailableStock() {
        return totalAvailableStock;
    }

    public void setTotalAvailableStock(BigDecimal totalAvailableStock) {
        this.totalAvailableStock = totalAvailableStock;
    }

    public Long getTotalMillingRecords() {
        return totalMillingRecords;
    }

    public void setTotalMillingRecords(Long totalMillingRecords) {
        this.totalMillingRecords = totalMillingRecords;
    }

    public BigDecimal getTotalMillingQuantity() {
        return totalMillingQuantity;
    }

    public void setTotalMillingQuantity(BigDecimal totalMillingQuantity) {
        this.totalMillingQuantity = totalMillingQuantity;
    }
}