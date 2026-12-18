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
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

@Service
@RequiredArgsConstructor
public class FinancialTransactionServiceImpl implements FinancialTransactionService {

    private static final int AMOUNT_SCALE = 2;
    private static final RoundingMode ROUNDING_MODE = RoundingMode.HALF_UP;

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

        // Create journal entry first (double-entry)
        String journalNumber = "JE-" + generateTransactionNumber();
        JournalEntry entry = new JournalEntry();
        entry.setJournalNumber(journalNumber);
        entry.setDescription(description != null ? description.trim() : "Income entry");
        entry.setReferenceType(referenceType);
        entry.setReferenceId(referenceId);
        entry.setStatus(JournalEntry.Status.DRAFT);

        // For income: debit the given cash/bank account, credit an Income/Revenue account
        BigDecimal amountWithScale = amount.setScale(AMOUNT_SCALE, ROUNDING_MODE);

        // Find an Income account for the credit side
        Account incomeAccount = accountRepository.findByAccountType(AccountType.INCOME).stream()
                .findFirst()
                .orElseThrow(() -> new IllegalStateException("No Income account configured. Please create an income account first."));

        JournalEntryLine debitLine = new JournalEntryLine();
        debitLine.setDebitAmount(amountWithScale);
        debitLine.setCreditAmount(BigDecimal.ZERO);
        debitLine.setAccount(account);

        JournalEntryLine creditLine = new JournalEntryLine();
        creditLine.setDebitAmount(BigDecimal.ZERO);
        creditLine.setCreditAmount(amountWithScale);
        creditLine.setAccount(incomeAccount);

        entry.addLine(debitLine);
        entry.addLine(creditLine);

        entry = journalEntryRepository.save(entry);

        // Save the financial transaction
        FinancialTransaction transaction = new FinancialTransaction();
        transaction.setTransactionNumber(generateTransactionNumber());
        transaction.setTransactionDate(LocalDateTime.now());
        transaction.setTransactionType(TransactionType.INCOME);
        transaction.setAccount(account);
        transaction.setAmount(amount);
        transaction.setDescription(description != null ? description.trim() : null);
        transaction.setPaymentMethod(paymentMethod != null ? paymentMethod : PaymentMethod.OTHER);
        transaction.setNotes(notes != null ? notes.trim() : null);
        transaction.setReferenceType(referenceType);
        transaction.setReferenceId(referenceId);
        transaction = transactionRepository.save(transaction);

        // Do NOT modify account.currentBalance here - journal entries drive balances
        // Balance updates will be handled separately or through a different mechanism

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

        // Create journal entry first (double-entry)
        String journalNumber = "JE-" + generateTransactionNumber();
        JournalEntry entry = new JournalEntry();
        entry.setJournalNumber(journalNumber);
        entry.setDescription(description != null ? description.trim() : "Expense entry");
        entry.setReferenceType(referenceType);
        entry.setReferenceId(referenceId);
        entry.setStatus(JournalEntry.Status.DRAFT);

        // For expense: debit an Expense account, credit the given cash/bank account
        BigDecimal amountWithScale = amount.setScale(AMOUNT_SCALE, ROUNDING_MODE);

        // Find an Expense account for the debit side
        Account expenseAccount = accountRepository.findByAccountType(AccountType.EXPENSE).stream()
                .findFirst()
                .orElseThrow(() -> new IllegalStateException("No Expense account configured. Please create an expense account first."));

        JournalEntryLine debitLine = new JournalEntryLine();
        debitLine.setDebitAmount(amountWithScale);
        debitLine.setCreditAmount(BigDecimal.ZERO);
        debitLine.setAccount(expenseAccount);

        JournalEntryLine creditLine = new JournalEntryLine();
        creditLine.setDebitAmount(BigDecimal.ZERO);
        creditLine.setCreditAmount(amountWithScale);
        creditLine.setAccount(account);

        entry.addLine(debitLine);
        entry.addLine(creditLine);

        entry = journalEntryRepository.save(entry);

        // Save the financial transaction
        FinancialTransaction transaction = new FinancialTransaction();
        transaction.setTransactionNumber(generateTransactionNumber());
        transaction.setTransactionDate(LocalDateTime.now());
        transaction.setTransactionType(TransactionType.EXPENSE);
        transaction.setAccount(account);
        transaction.setAmount(amount);
        transaction.setDescription(description != null ? description.trim() : null);
        transaction.setPaymentMethod(paymentMethod != null ? paymentMethod : PaymentMethod.OTHER);
        transaction.setNotes(notes != null ? notes.trim() : null);
        transaction.setReferenceType(referenceType);
        transaction.setReferenceId(referenceId);
        transaction = transactionRepository.save(transaction);

        // Do NOT modify account.currentBalance here - journal entries drive balances
        // Balance updates will be handled separately or through a different mechanism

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

        // Create journal entry first (double-entry for transfer)
        String journalNumber = "JE-" + generateTransactionNumber();
        JournalEntry entry = new JournalEntry();
        entry.setJournalNumber(journalNumber);
        entry.setDescription(description != null ? description.trim() : "Transfer entry");
        entry.setReferenceType(TransactionType.TRANSFER);
        entry.setReferenceId(fromAccountId);
        entry.setStatus(JournalEntry.Status.DRAFT);

        // For transfer: debit toAccount (destination), credit fromAccount (source)
        BigDecimal amountWithScale = amount.setScale(AMOUNT_SCALE, ROUNDING_MODE);

        JournalEntryLine debitLine = new JournalEntryLine();
        debitLine.setDebitAmount(amountWithScale);
        debitLine.setCreditAmount(BigDecimal.ZERO);
        debitLine.setAccount(toAccount);

        JournalEntryLine creditLine = new JournalEntryLine();
        creditLine.setDebitAmount(BigDecimal.ZERO);
        creditLine.setCreditAmount(amountWithScale);
        creditLine.setAccount(fromAccount);

        entry.addLine(debitLine);
        entry.addLine(creditLine);

        entry = journalEntryRepository.save(entry);

        // Save the financial transaction
        FinancialTransaction transaction = new FinancialTransaction();
        transaction.setTransactionNumber(generateTransactionNumber());
        transaction.setTransactionDate(LocalDateTime.now());
        transaction.setTransactionType(TransactionType.TRANSFER);
        transaction.setAccount(fromAccount);
        transaction.setAmount(amount);
        transaction.setDescription(description != null ? description.trim() : null);
        transaction.setPaymentMethod(paymentMethod != null ? paymentMethod : PaymentMethod.OTHER);
        transaction.setNotes(notes != null ? notes.trim() : null);
        transaction.setReferenceType(TransactionType.TRANSFER);
        transaction.setReferenceId(fromAccountId);
        transaction = transactionRepository.save(transaction);

        // Do NOT modify account.currentBalance here - journal entries drive balances
        // Balance updates will be handled separately or through a different mechanism

        return transaction;
    }

    @Override
    @Transactional(readOnly = true)
    public FinancialTransaction getTransactionById(Long id) {
        FinancialTransaction transaction = transactionRepository.findById(id)
                .orElseThrow(() -> ResourceNotFoundException.of("FinancialTransaction", "id", id));
        // Force initialization of account proxy while session is open
        if (transaction.getAccount() != null) {
            final String code = transaction.getAccount().getAccountCode();
        }
        return transaction;
    }

    @Override
    @Transactional(readOnly = true)
    public List<FinancialTransaction> getAllTransactions() {
        List<FinancialTransaction> transactions = transactionRepository.findAllByOrderByTransactionDateDesc();
        for (FinancialTransaction transaction : transactions) {
            if (transaction.getAccount() != null) {
                // Force initialization of account proxy while session is open
                final String code = transaction.getAccount().getAccountCode();
            }
        }
        return transactions;
    }

    @Override
    @Transactional(readOnly = true)
    public List<FinancialTransaction> searchTransactions(String keyword) {
        List<FinancialTransaction> transactions;
        if (keyword == null || keyword.isBlank()) {
            transactions = getAllTransactions();
        } else {
            transactions = transactionRepository.findByDescriptionContaining(keyword);
        }
        for (FinancialTransaction transaction : transactions) {
            if (transaction.getAccount() != null) {
                // Force initialization of account proxy while session is open
                final String code = transaction.getAccount().getAccountCode();
            }
        }
        return transactions;
    }

    @Override
    @Transactional(readOnly = true)
    public List<FinancialTransaction> filterByType(TransactionType type) {
        List<FinancialTransaction> transactions = transactionRepository.findByTransactionType(type);
        for (FinancialTransaction transaction : transactions) {
            if (transaction.getAccount() != null) {
                final String code = transaction.getAccount().getAccountCode();
            }
        }
        return transactions;
    }

    @Override
    @Transactional(readOnly = true)
    public List<FinancialTransaction> filterByAccount(Long accountId) {
        List<FinancialTransaction> transactions = transactionRepository.findByAccountIdOrderByTransactionDateDesc(accountId);
        for (FinancialTransaction transaction : transactions) {
            if (transaction.getAccount() != null) {
                final String code = transaction.getAccount().getAccountCode();
            }
        }
        return transactions;
    }

    @Override
    @Transactional(readOnly = true)
    public List<FinancialTransaction> filterByDateRange(LocalDateTime startDate, LocalDateTime endDate) {
        List<FinancialTransaction> transactions = transactionRepository.findByTransactionDateBetweenOrderByTransactionDateDesc(startDate, endDate);
        for (FinancialTransaction transaction : transactions) {
            if (transaction.getAccount() != null) {
                final String code = transaction.getAccount().getAccountCode();
            }
        }
        return transactions;
    }

    @Override
    @Transactional(readOnly = true)
    public List<FinancialTransaction> filterByPaymentMethod(PaymentMethod method) {
        List<FinancialTransaction> transactions = transactionRepository.findByPaymentMethod(method);
        for (FinancialTransaction transaction : transactions) {
            if (transaction.getAccount() != null) {
                final String code = transaction.getAccount().getAccountCode();
            }
        }
        return transactions;
    }

    private String generateTransactionNumber() {
        // Simple sequence generation - in production would use database sequence
        return "TXN-" + System.currentTimeMillis();
    }
}