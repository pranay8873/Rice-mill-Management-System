package com.ricemill.management.sales.dto.request;

import jakarta.validation.constraints.*;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import java.math.BigDecimal;

/** Payload for recording a payment against a sales order. */
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class SalesPaymentRequestDTO {

    @Positive(message = "Payment amount must be positive")
    @DecimalMin(value = "0.01", inclusive = false, message = "Payment amount must be greater than zero")
    private BigDecimal amount;

    @Size(max = 200, message = "Payment notes must not exceed 200 characters")
    private String notes;
}