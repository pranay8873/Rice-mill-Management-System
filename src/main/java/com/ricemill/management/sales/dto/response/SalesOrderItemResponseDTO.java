package com.ricemill.management.sales.dto.response;

import com.ricemill.management.inventory.entity.InventoryItem;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import java.math.BigDecimal;
import java.time.LocalDateTime;

/** Outbound representation of a sales order item. */
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class SalesOrderItemResponseDTO {

    private Long id;
    private Long inventoryItemId;
    private String inventoryItemName;
    private String itemCode;
    private BigDecimal quantity;
    private BigDecimal unitPrice;
    private BigDecimal discountAmount;
    private BigDecimal taxAmount;
    private BigDecimal lineTotal;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}