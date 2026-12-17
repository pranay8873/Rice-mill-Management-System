package com.ricemill.management.sales.dto.response;

import com.ricemill.management.customer.enums.CustomerType;
import com.ricemill.management.sales.enums.PaymentStatus;
import com.ricemill.management.sales.enums.SalesOrderStatus;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import java.math.BigDecimal;
import java.time.LocalDate;

/** Read-only summary of a sales order. */
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class SalesOrderSummaryDTO {

    private Long id;
    private String orderNumber;
    private LocalDate orderDate;
    private SalesOrderStatus orderStatus;
    private PaymentStatus paymentStatus;
    private BigDecimal totalAmount;
    private BigDecimal paidAmount;
    private BigDecimal outstandingAmount;
    private BigDecimal availableCredit; // for reference, from customer account
    private String customerName;
    private CustomerType customerType;
}