package com.ricemill.management.customer.dto.response;

import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.math.BigDecimal;

/**
 * Read-only account summary for a customer.
 */
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class CustomerAccountSummaryDTO {

    private Long customerId;
    private String customerCode;
    private String customerName;
    private BigDecimal creditLimit;
    private BigDecimal outstandingBalance;
    private BigDecimal availableCredit;
}