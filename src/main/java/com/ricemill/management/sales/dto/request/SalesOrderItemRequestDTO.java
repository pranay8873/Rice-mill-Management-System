package com.ricemill.management.sales.dto.request;

import jakarta.validation.constraints.*;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import java.math.BigDecimal;

/** One line item in a sales order request. */
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class SalesOrderItemRequestDTO {

    /** Inventory item being sold. Must exist, be active, and be MILL_OWNED. */
    @NotNull(message = "Inventory item ID is required")
    private Long inventoryItemId;

    @Positive(message = "Quantity must be positive")
    @DecimalMin(value = "0.01", inclusive = false, message = "Quantity must be greater than zero")
    private BigDecimal quantity;

    @PositiveOrZero(message = "Unit price must be non-negative")
    @DecimalMin(value = "0.0", inclusive = true, message = "Unit price must be non-negative")
    private BigDecimal unitPrice;

    @DecimalMin(value = "0.0", inclusive = true, message = "Discount amount must be non-negative")
    private BigDecimal discountAmount;

    @DecimalMin(value = "0.0", inclusive = true, message = "Tax amount must be non-negative")
    private BigDecimal taxAmount;
}