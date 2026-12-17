package com.ricemill.management.sales.dto.request;

import jakarta.validation.constraints.*;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import java.math.BigDecimal;
import java.time.LocalDate;

/** Input payload for updating a draft sales order. */
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class SalesOrderUpdateDTO {

    @Size(max = 30, message = "Delivery date must not exceed 30 characters")
    private String deliveryDate;

    @DecimalMin(value = "0.0", inclusive = true, message = "Discount amount must be non-negative")
    private BigDecimal discountAmount;

    @Size(max = 500, message = "Notes must not exceed 500 characters")
    private String notes;
}