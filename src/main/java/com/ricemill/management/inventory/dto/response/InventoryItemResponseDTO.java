package com.ricemill.management.inventory.dto.response;

import com.ricemill.management.inventory.enums.InventoryCategory;
import com.ricemill.management.inventory.enums.UnitOfMeasurement;
import com.ricemill.management.milling.enums.OwnershipType;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * Outbound representation of an inventory item.
 *
 * <p>{@code stockValue} and {@code lowStock} are derived by the mapper: the former is
 * {@code currentStock * unitCost} and the latter is true when stock has reached the reorder
 * point. Both are convenience values for clients and are never stored.</p>
 */
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class InventoryItemResponseDTO {

    private Long id;
    private String itemCode;
    private String itemName;
    private InventoryCategory category;
    private OwnershipType ownershipType;
    private UnitOfMeasurement unitOfMeasurement;
    private BigDecimal currentStock;
    private BigDecimal minimumStockLevel;
    private BigDecimal maximumStockLevel;
    private BigDecimal unitCost;
    private BigDecimal stockValue;
    private boolean lowStock;
    private Boolean active;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}
