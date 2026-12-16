package com.ricemill.management.inventory.dto.response;

import com.ricemill.management.inventory.enums.ReferenceType;
import com.ricemill.management.inventory.enums.TransactionType;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * Outbound representation of a single stock movement, including the item snapshot it affected.
 */
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class InventoryTransactionResponseDTO {

    private Long id;
    private Long inventoryItemId;
    private String itemCode;
    private String itemName;
    private TransactionType transactionType;
    private BigDecimal quantity;
    private BigDecimal unitCost;
    private BigDecimal totalCost;
    private LocalDateTime transactionDate;
    private ReferenceType referenceType;
    private Long referenceId;
    private String notes;
    private LocalDateTime createdAt;
}
