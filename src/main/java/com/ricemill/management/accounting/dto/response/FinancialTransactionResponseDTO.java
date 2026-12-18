package com.ricemill.management.accounting.dto.response;

import com.ricemill.management.accounting.enums.PaymentMethod;
import com.ricemill.management.accounting.enums.TransactionType;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import java.math.BigDecimal;
import java.time.LocalDateTime;

/** DTO for FinancialTransaction API responses - avoids lazy loading issues. */
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class FinancialTransactionResponseDTO {

    private Long id;
    private String transactionNumber;
    private LocalDateTime transactionDate;
    private TransactionType transactionType;
    private Long accountId;
    private String accountCode;
    private String accountName;
    private BigDecimal amount;
    private String description;
    private TransactionType referenceType;
    private Long referenceId;
    private PaymentMethod paymentMethod;
    private String notes;
    private LocalDateTime createdAt;
}