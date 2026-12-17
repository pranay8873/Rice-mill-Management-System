package com.ricemill.management.sales.dto.response;

import com.ricemill.management.customer.enums.CustomerType;
import com.ricemill.management.inventory.entity.InventoryItem;
import com.ricemill.management.sales.enums.PaymentStatus;
import com.ricemill.management.sales.enums.SalesOrderStatus;
import jakarta.persistence.Lob;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

/** Outbound representation of a sales order. */
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class SalesOrderResponseDTO {

    private Long id;
    private String orderNumber;
    private Long customerId;
    private String customerName;
    private CustomerType customerType;
    private LocalDate orderDate;
    private LocalDate deliveryDate;
    private SalesOrderStatus orderStatus;
    private PaymentStatus paymentStatus;
    private BigDecimal subtotal;
    private BigDecimal discountAmount;
    private BigDecimal taxAmount;
    private BigDecimal totalAmount;
    private BigDecimal paidAmount;
    private BigDecimal outstandingAmount;
    private Boolean stockDeducted;
    private String notes;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
    private List<SalesOrderItemResponseDTO> items;
}