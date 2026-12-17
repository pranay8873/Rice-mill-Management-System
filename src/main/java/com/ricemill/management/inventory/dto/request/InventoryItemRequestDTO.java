package com.ricemill.management.inventory.dto.request;

import com.ricemill.management.inventory.enums.InventoryCategory;
import com.ricemill.management.inventory.enums.UnitOfMeasurement;
import com.ricemill.management.milling.enums.OwnershipType;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.math.BigDecimal;

/**
 * Input payload for creating or updating an inventory item.
 *
 * <p>{@code currentStock} is intentionally absent: stock is owned by the server and only moves
 * through stock operations, each of which writes an inventory transaction. On create an optional
 * {@code openingStock} seeds the item and is recorded as an opening {@code STOCK_IN} movement.</p>
 *
 * <p>{@code itemCode} is optional. When omitted the service generates the next {@code ITM000001}
 * style code; when supplied it must be unique.</p>
 */
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class InventoryItemRequestDTO {

    @Size(max = 30, message = "Item code must not exceed 30 characters")
    private String itemCode;

    @NotBlank(message = "Item name is required")
    @Size(max = 150, message = "Item name must not exceed 150 characters")
    private String itemName;

    @NotNull(message = "Category is required")
    private InventoryCategory category;

    @NotNull(message = "Unit of measurement is required")
    private UnitOfMeasurement unitOfMeasurement;

    /** Optional. Only read on create; ignored by an update so stock can only move through the ledger. */
    @DecimalMin(value = "0.0", message = "Opening stock must be greater than or equal to zero")
    @Digits(integer = 9, fraction = 3, message = "Opening stock must have at most 9 digits and 3 decimals")
    private BigDecimal openingStock;

    @NotNull(message = "Minimum stock level is required")
    @DecimalMin(value = "0.0", message = "Minimum stock level must be greater than or equal to zero")
    @Digits(integer = 9, fraction = 3, message = "Minimum stock level must have at most 9 digits and 3 decimals")
    private BigDecimal minimumStockLevel;

    @NotNull(message = "Maximum stock level is required")
    @DecimalMin(value = "0.0", inclusive = false, message = "Maximum stock level must be greater than zero")
    @Digits(integer = 9, fraction = 3, message = "Maximum stock level must have at most 9 digits and 3 decimals")
    private BigDecimal maximumStockLevel;

    @NotNull(message = "Unit cost is required")
    @DecimalMin(value = "0.0", message = "Unit cost must be greater than or equal to zero")
    @Digits(integer = 10, fraction = 2, message = "Unit cost must have at most 10 digits and 2 decimals")
    private BigDecimal unitCost;

    @Pattern(regexp = "^(MILL_OWNED|FARMER_OWNED)$", message = "Ownership type must be MILL_OWNED or FARMER_OWNED")
    private String ownershipType;

}
