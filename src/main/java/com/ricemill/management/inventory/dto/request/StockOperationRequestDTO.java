package com.ricemill.management.inventory.dto.request;

import com.ricemill.management.inventory.enums.ReferenceType;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.math.BigDecimal;

/**
 * Input payload for a stock-in or stock-out movement.
 *
 * <p>{@code unitCost} defaults to the item's current valuation rate, and
 * {@code referenceType}/{@code referenceId} default to a manual movement.</p>
 */
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class StockOperationRequestDTO {

    @NotNull(message = "Quantity is required")
    @DecimalMin(value = "0.0", inclusive = false, message = "Quantity must be greater than zero")
    @Digits(integer = 9, fraction = 3, message = "Quantity must have at most 9 digits and 3 decimals")
    private BigDecimal quantity;

    /** Optional. When omitted the item's current unit cost is used for valuation. */
    @DecimalMin(value = "0.0", message = "Unit cost must be greater than or equal to zero")
    @Digits(integer = 10, fraction = 2, message = "Unit cost must have at most 10 digits and 2 decimals")
    private BigDecimal unitCost;

    /** Optional. Defaults to {@link ReferenceType#MANUAL}. */
    private ReferenceType referenceType;

    /** Optional identifier of the source document, e.g. a milling batch id. */
    private Long referenceId;

    @Size(max = 500, message = "Notes must not exceed 500 characters")
    private String notes;
}
