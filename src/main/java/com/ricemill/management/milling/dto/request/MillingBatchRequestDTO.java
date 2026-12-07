package com.ricemill.management.milling.dto.request;

import com.ricemill.management.milling.enums.MillingType;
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
 * Input payload for recording or updating a milling batch.
 *
 * <p>Derived values ({@code totalOutputWeight}, {@code processingLossWeight},
 * {@code totalMillingCharge}, {@code balanceAmount}, {@code paymentStatus},
 * {@code ownershipType}), the generated {@code batchCode} and all timestamps are absent on
 * purpose: they are owned by the server and cannot be supplied by a client.</p>
 *
 * <p>{@code procurementId} must be present for {@link MillingType#DIRECT_PROCUREMENT} and must
 * be null for {@link MillingType#CUSTOM_MILLING}; this cross-field rule is enforced by the
 * service layer.</p>
 */
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class MillingBatchRequestDTO {

    @NotNull(message = "Farmer id is required")
    private Long farmerId;

    /** Null for custom milling; required for direct procurement milling. */
    private Long procurementId;

    @NotNull(message = "Milling type is required")
    private MillingType millingType;

    @NotNull(message = "Milling date is required")
    private LocalDate millingDate;

    @NotBlank(message = "Paddy variety is required")
    @Size(max = 100, message = "Paddy variety must not exceed 100 characters")
    private String paddyVariety;

    @NotNull(message = "Input paddy weight is required")
    @DecimalMin(value = "0.0", inclusive = false, message = "Input paddy weight must be greater than zero")
    @Digits(integer = 9, fraction = 3, message = "Input paddy weight must have at most 9 digits and 3 decimals")
    private BigDecimal inputPaddyWeight;

    @NotNull(message = "Head rice weight is required")
    @DecimalMin(value = "0.0", message = "Head rice weight must be greater than or equal to zero")
    @Digits(integer = 9, fraction = 3, message = "Head rice weight must have at most 9 digits and 3 decimals")
    private BigDecimal headRiceWeight;

    @NotNull(message = "Broken rice weight is required")
    @DecimalMin(value = "0.0", message = "Broken rice weight must be greater than or equal to zero")
    @Digits(integer = 9, fraction = 3, message = "Broken rice weight must have at most 9 digits and 3 decimals")
    private BigDecimal brokenRiceWeight;

    @NotNull(message = "Bran weight is required")
    @DecimalMin(value = "0.0", message = "Bran weight must be greater than or equal to zero")
    @Digits(integer = 9, fraction = 3, message = "Bran weight must have at most 9 digits and 3 decimals")
    private BigDecimal branWeight;

    @NotNull(message = "Husk weight is required")
    @DecimalMin(value = "0.0", message = "Husk weight must be greater than or equal to zero")
    @Digits(integer = 9, fraction = 3, message = "Husk weight must have at most 9 digits and 3 decimals")
    private BigDecimal huskWeight;

    /** Optional; when omitted the batch is treated as a zero-charge milling operation. */
    @DecimalMin(value = "0.0", message = "Milling charge per kg must be greater than or equal to zero")
    @Digits(integer = 10, fraction = 2, message = "Milling charge per kg must have at most 10 digits and 2 decimals")
    private BigDecimal millingChargePerKg;

    /** Optional; when omitted nothing has been paid yet. */
    @DecimalMin(value = "0.0", message = "Paid amount must be greater than or equal to zero")
    @Digits(integer = 12, fraction = 2, message = "Paid amount must have at most 12 digits and 2 decimals")
    private BigDecimal paidAmount;

    @Size(max = 500, message = "Notes must not exceed 500 characters")
    private String notes;
}
