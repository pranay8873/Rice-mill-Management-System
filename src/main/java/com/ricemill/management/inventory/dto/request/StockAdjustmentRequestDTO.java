package com.ricemill.management.inventory.dto.request;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.math.BigDecimal;

/**
 * Input payload for correcting stock to a physically counted level.
 *
 * <p>The applied movement is the difference between {@code newQuantity} and the stock on record,
 * recorded as an {@code ADJUSTMENT} transaction. A {@code reason} is mandatory because an
 * adjustment without justification is not auditable.</p>
 */
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class StockAdjustmentRequestDTO {

    @NotNull(message = "New quantity is required")
    @DecimalMin(value = "0.0", message = "New quantity must be greater than or equal to zero")
    @Digits(integer = 9, fraction = 3, message = "New quantity must have at most 9 digits and 3 decimals")
    private BigDecimal newQuantity;

    @NotBlank(message = "Adjustment reason is required")
    @Size(max = 500, message = "Adjustment reason must not exceed 500 characters")
    private String reason;

    /** Optional. When omitted the item's current unit cost is used for valuation. */
    @DecimalMin(value = "0.0", message = "Unit cost must be greater than or equal to zero")
    @Digits(integer = 10, fraction = 2, message = "Unit cost must have at most 10 digits and 2 decimals")
    private BigDecimal unitCost;
}
