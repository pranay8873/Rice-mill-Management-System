package com.ricemill.management.inventory.dto.report;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/** DTO for inventory movement report */
public class InventoryMovementDTO {

    private Long itemId;
    private String itemCode;
    private String itemName;
    private String category;
    private String transactionType;
    private BigDecimal quantity;
    private BigDecimal unitCost;
    private BigDecimal totalCost;
    private LocalDateTime transactionDate;
    private String notes;

    public InventoryMovementDTO() {}

    public InventoryMovementDTO(Long itemId, String itemCode, String itemName, String category,
                                String transactionType, BigDecimal quantity, BigDecimal unitCost,
                                BigDecimal totalCost, LocalDateTime transactionDate, String notes) {
        this.itemId = itemId;
        this.itemCode = itemCode;
        this.itemName = itemName;
        this.category = category;
        this.transactionType = transactionType;
        this.quantity = quantity;
        this.unitCost = unitCost;
        this.totalCost = totalCost;
        this.transactionDate = transactionDate;
        this.notes = notes;
    }

    // Getters and setters
    public Long getItemId() { return itemId; }
    public void setItemId(Long itemId) { this.itemId = itemId; }

    public String getItemCode() { return itemCode; }
    public void setItemCode(String itemCode) { this.itemCode = itemCode; }

    public String getItemName() { return itemName; }
    public void setItemName(String itemName) { this.itemName = itemName; }

    public String getCategory() { return category; }
    public void setCategory(String category) { this.category = category; }

    public String getTransactionType() { return transactionType; }
    public void setTransactionType(String transactionType) { this.transactionType = transactionType; }

    public BigDecimal getQuantity() { return quantity; }
    public void setQuantity(BigDecimal quantity) { this.quantity = quantity; }

    public BigDecimal getUnitCost() { return unitCost; }
    public void setUnitCost(BigDecimal unitCost) { this.unitCost = unitCost; }

    public BigDecimal getTotalCost() { return totalCost; }
    public void setTotalCost(BigDecimal totalCost) { this.totalCost = totalCost; }

    public LocalDateTime getTransactionDate() { return transactionDate; }
    public void setTransactionDate(LocalDateTime transactionDate) { this.transactionDate = transactionDate; }

    public String getNotes() { return notes; }
    public void setNotes(String notes) { this.notes = notes; }
}