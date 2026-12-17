package com.ricemill.management.accounting.service.impl;

import com.ricemill.management.accounting.entity.*;
import com.ricemill.management.accounting.enums.*;
import com.ricemill.management.accounting.repository.*;
import com.ricemill.management.common.exception.ResourceNotFoundException;
import com.ricemill.management.accounting.service.FinancialTransactionService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

@Service
@RequiredArgsConstructor
public class FinancialTransactionServiceImpl implements FinancialTransactionService {

    private final FinancialTransactionRepository transactionRepository;
    private final AccountRepository accountRepository;
    private final JournalEntryRepository journalEntryRepository;

    @Override
    @Transactional
    public FinancialTransaction recordIncome(Long accountId, BigDecimal amount, String description,
                                           PaymentMethod paymentMethod, String notes, Long referenceId, TransactionType referenceType) {
        Account account = accountRepository.findByIdAndIsActiveTrue(accountId)
                .orElseThrow(() -> ResourceNotFoundException.of("Account", "id", accountId));

        if (amount.compareTo(BigDecimal.ZERO) <= 0) {
            throw new IllegalArgumentException("Amount must be greater than zero");
        }

        FinancialTransaction transaction = new FinancialTransaction();
        transaction.setTransactionNumber(generateTransactionNumber());
        transaction.setTransactionDate(LocalDateTime.now());
        transaction.setTransactionType(TransactionType.INCOME);
        transaction.setAccount(account);
        transaction.setAmount(amount);
        transaction.setDescription(description);
        transaction.setPaymentMethod(paymentMethod != null ? paymentMethod : PaymentMethod.OTHER);
        transaction.setNotes(notes);
        transaction.setReferenceType(referenceType);
        transaction.setReferenceId(referenceId);
        transaction = transactionRepository.save(transaction);

        // Update account current balance
        account.setCurrentBalance(account.getCurrentBalance().add(amount));
        accountRepository.save(account);

        // Create journal entry for double-entry accounting
        // For income: debit Cash/Bank, credit the revenue account
        // We'll create a journal entry with the appropriate lines
        // But this is optional - the core transaction is recorded

        return transaction;
    }

    @Override
    @Transactional
    public FinancialTransaction recordExpense(Long accountId, BigDecimal amount, String description,
                                             PaymentMethod paymentMethod, String notes, Long referenceId, TransactionType referenceType) {
        Account account = accountRepository.findByIdAndIsActiveTrue(accountId)
                .orElseThrow(() -> ResourceNotFoundException.of("Account", "id", accountId));

        if (amount.compareTo(BigDecimal.ZERO) <= 0) {
            throw new IllegalArgumentException("Amount must be greater than zero");
        }

        FinancialTransaction transaction = new FinancialTransaction();
        transaction.setTransactionNumber(generateTransactionNumber());
        transaction.setTransactionDate(LocalDateTime.now());
        transaction.setTransactionType(TransactionType.EXPENSE);
        transaction.setAccount(account);
        transaction.setAmount(amount);
        transaction.setDescription(description);
        transaction.setPaymentMethod(paymentMethod != null ? paymentMethod : PaymentMethod.OTHER);
        transaction.setNotes(notes);
        transaction.setReferenceType(referenceType);
        transaction.setReferenceId(referenceId);
        transaction = transactionRepository.save(transaction);

        // Update account current balance (decrease)
        account.setCurrentBalance(account.getCurrentBalance().subtract(amount));
        accountRepository.save(account);

        return transaction;
    }

    @Override
    @Transactional
    public FinancialTransaction recordTransfer(Long fromAccountId, Long toAccountId, BigDecimal amount,
                                               PaymentMethod paymentMethod, String description, String notes) {
        Account fromAccount = accountRepository.findByIdAndIsActiveTrue(fromAccountId)
                .orElseThrow(() -> ResourceNotFoundException.of("Account", "id", fromAccountId));
        Account toAccount = accountRepository.findByIdAndIsActiveTrue(toAccountId)
                .orElseThrow(() -> ResourceNotFoundException.of("Account", "id", toAccountId));

        if (amount.compareTo(BigDecimal.ZERO) <= 0) {
            throw new IllegalArgumentException("Amount must be greater than zero");
        }
        if (fromAccount.getCurrentBalance().compareTo(amount) < 0) {
            throw new IllegalArgumentException("Insufficient balance in source account");
        }

        // Record the transaction - we'll use one account as the primary
        // The double-entry will be handled via journal entries separately
        FinancialTransaction transaction = new FinancialTransaction();
        transaction.setTransactionNumber(generateTransactionNumber());
        transaction.setTransactionDate(LocalDateTime.now());
        transaction.setTransactionType(TransactionType.TRANSFER);
        // For transfers, we'll use the fromAccount as the primary
        transaction.setAccount(fromAccount);
        transaction.setAmount(amount);
        transaction.setDescription(description);
        transaction.setPaymentMethod(paymentMethod != null ? paymentMethod : PaymentMethod.OTHER);
        transaction.setNotes(notes);
        transaction = transactionRepository.save(transaction);

        // Update both account balances
        fromAccount.setCurrentBalance(fromAccount.getCurrentBalance().subtract(amount));
        toAccount.setCurrentBalance(toAccount.getCurrentBalance().add(amount));
        accountRepository.save(fromAccount);
        accountRepository.save(toAccount);

        return transaction;
    }

    @Override
    public FinancialTransaction getTransactionById(Long id) {
        return transactionRepository.findById(id)
                .orElseThrow(() -> ResourceNotFoundException.of("FinancialTransaction", "id", id));
    }

    @Override
    public List<FinancialTransaction> getAllTransactions() {
        return transactionRepository.findAllByOrderByTransactionDateDesc();
    }

    @Override
    public List<FinancialTransaction> searchTransactions(String keyword) {
        if (keyword == null || keyword.isBlank()) {
            return getAllTransactions();
        }
        return transactionRepository.findByDescriptionContaining(keyword);
    }

    @Override
    public List<FinancialTransaction> filterByType(TransactionType type) {
        return transactionRepository.findByTransactionType(type);
    }

    @Override
    public List<FinancialTransaction> filterByAccount(Long accountId) {
        return transactionRepository.findByAccountIdOrderByTransactionDateDesc(accountId);
    }

    @Override
    public List<FinancialTransaction> filterByDateRange(LocalDateTime startDate, LocalDateTime endDate) {
        return transactionRepository.findByTransactionDateBetweenOrderByTransactionDateDesc(startDate, endDate);
    }

    @Override
    public List<FinancialTransaction> filterByPaymentMethod(PaymentMethod method) {
        return transactionRepository.findByPaymentMethod(method);
    }

    private String generateTransactionNumber() {
        // Simple sequence generation - in production would use database sequence
        return "TXN-" + System.currentTimeMillis();
    }
}