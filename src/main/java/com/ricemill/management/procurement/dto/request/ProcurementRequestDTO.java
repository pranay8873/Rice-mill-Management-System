package com.ricemill.management.procurement.dto.request;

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
import java.time.LocalDate;

/**
 * Input payload for recording or updating a paddy procurement.
 *
 * <p>Derived values ({@code netWeight}, {@code totalAmount}, {@code balanceAmount},
 * {@code paymentStatus}), the generated {@code procurementCode} and all timestamps are absent on
 * purpose: they are owned by the server and cannot be supplied by a client.</p>
 */
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class ProcurementRequestDTO {

    @NotNull(message = "Farmer id is required")
    private Long farmerId;

    @NotNull(message = "Procurement date is required")
    private LocalDate procurementDate;

    @NotBlank(message = "Paddy variety is required")
    @Size(max = 100, message = "Paddy variety must not exceed 100 characters")
    private String paddyVariety;

    @NotNull(message = "Gross weight is required")
    @DecimalMin(value = "0.0", inclusive = false, message = "Gross weight must be greater than zero")
    @Digits(integer = 9, fraction = 3, message = "Gross weight must have at most 9 digits and 3 decimals")
    private BigDecimal grossWeight;

    @NotNull(message = "Tare weight is required")
    @DecimalMin(value = "0.0", message = "Tare weight must be greater than or equal to zero")
    @Digits(integer = 9, fraction = 3, message = "Tare weight must have at most 9 digits and 3 decimals")
    private BigDecimal tareWeight;

    @NotNull(message = "Price per kg is required")
    @DecimalMin(value = "0.0", inclusive = false, message = "Price per kg must be greater than zero")
    @Digits(integer = 10, fraction = 2, message = "Price per kg must have at most 10 digits and 2 decimals")
    private BigDecimal pricePerKg;

    /** Optional; when omitted the purchase is treated as fully unpaid. */
    @DecimalMin(value = "0.0", message = "Paid amount must be greater than or equal to zero")
    @Digits(integer = 12, fraction = 2, message = "Paid amount must have at most 12 digits and 2 decimals")
    private BigDecimal paidAmount;

    @Size(max = 20, message = "Vehicle number must not exceed 20 characters")
    private String vehicleNumber;

    @Size(max = 500, message = "Notes must not exceed 500 characters")
    private String notes;
}
