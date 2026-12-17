package com.ricemill.management.accounting.repository;

import com.ricemill.management.accounting.entity.FinancialTransaction;
import com.ricemill.management.accounting.enums.TransactionType;
import com.ricemill.management.accounting.enums.PaymentMethod;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;
import java.time.LocalDateTime;
import java.util.List;

@Repository
public interface FinancialTransactionRepository extends JpaRepository<FinancialTransaction, Long> {

    List<FinancialTransaction> findByTransactionType(TransactionType type);

    List<FinancialTransaction> findByAccountIdOrderByTransactionDateDesc(Long accountId);

    List<FinancialTransaction> findByTransactionDateBetweenOrderByTransactionDateDesc(
            LocalDateTime startDate, LocalDateTime endDate);

    List<FinancialTransaction> findByPaymentMethod(PaymentMethod method);

    List<FinancialTransaction> findAllByOrderByTransactionDateDesc();

    List<FinancialTransaction> findByDescriptionContaining(String keyword);

    List<FinancialTransaction> findByReferenceTypeAndReferenceId(String referenceType, Long referenceId);
}