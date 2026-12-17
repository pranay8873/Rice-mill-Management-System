package com.ricemill.management.sales.dto.request;

import com.ricemill.management.customer.enums.CustomerType;
import com.ricemill.management.inventory.entity.InventoryItem;
import jakarta.validation.constraints.*;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

/** Input payload for creating a sales order (draft). */
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class SalesOrderRequestDTO {

    /** Customer who placed the order. Must exist and be active. */
    @NotNull(message = "Customer ID is required")
    private Long customerId;

    @NotNull(message = "Order date is required")
    private LocalDate orderDate;

    @Size(max = 30, message = "Delivery date must not exceed 30 characters")
    private String deliveryDate;

    @DecimalMin(value = "0.0", inclusive = true, message = "Discount amount must be non-negative")
    private BigDecimal discountAmount;

    @Size(max = 500, message = "Notes must not exceed 500 characters")
    private String notes;

    /** Order items; must not be empty. */
    @NotEmpty(message = "Order must contain at least one item")
    private List<SalesOrderItemRequestDTO> items;
}