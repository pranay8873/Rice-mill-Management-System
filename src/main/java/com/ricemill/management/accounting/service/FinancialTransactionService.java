package com.ricemill.management.accounting.service;

import com.ricemill.management.accounting.entity.FinancialTransaction;
import com.ricemill.management.accounting.enums.PaymentMethod;
import com.ricemill.management.accounting.enums.TransactionType;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

public interface FinancialTransactionService {

    FinancialTransaction recordIncome(Long accountId, BigDecimal amount, String description,
                                       PaymentMethod paymentMethod, String notes, Long referenceId, TransactionType referenceType);

    FinancialTransaction recordExpense(Long accountId, BigDecimal amount, String description,
                                      PaymentMethod paymentMethod, String notes, Long referenceId, TransactionType referenceType);

    FinancialTransaction recordTransfer(Long fromAccountId, Long toAccountId, BigDecimal amount,
                                       PaymentMethod paymentMethod, String description, String notes);

    FinancialTransaction getTransactionById(Long id);

    List<FinancialTransaction> getAllTransactions();

    List<FinancialTransaction> searchTransactions(String keyword);

    List<FinancialTransaction> filterByType(TransactionType type);

    List<FinancialTransaction> filterByAccount(Long accountId);

    List<FinancialTransaction> filterByDateRange(LocalDateTime startDate, LocalDateTime endDate);

    List<FinancialTransaction> filterByPaymentMethod(PaymentMethod method);
}