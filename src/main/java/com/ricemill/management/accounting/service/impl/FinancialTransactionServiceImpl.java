package com.ricemill.management.accounting.service.impl;

import com.ricemill.management.accounting.entity.*;
import com.ricemill.management.accounting.enums.*;
import com.ricemill.management.accounting.repository.*;
import com.ricemill.management.common.exception.ResourceNotFoundException;
import com.ricemill.management.accounting.service.FinancialTransactionService;
import com.ricemill.management.accounting.service.JournalEntryService;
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
    private final JournalEntryService journalEntryService;

    @Override
    @Transactional
    public FinancialTransaction recordIncome(Long accountId, BigDecimal amount, String description,
                                           PaymentMethod paymentMethod, String notes, Long referenceId, TransactionType referenceType) {
        Account account = accountRepository.findByIdAndIsActiveTrue(accountId)
                .orElseThrow(() -> ResourceNotFoundException.of("Account", "id", accountId));

        if (amount.compareTo(BigDecimal.ZERO) <= 0) {
            throw new IllegalArgumentException("Amount must be greater than zero");
        }

        // Duplicate prevention: check if a journal entry already exists for this reference
        if (referenceType != null && referenceId != null) {
            List<JournalEntry> existing = journalEntryRepository.findByReferenceTypeAndReferenceId(referenceType, referenceId);
            if (!existing.isEmpty()) {
                throw new IllegalArgumentException("A journal entry already exists for this reference");
            }
        }

        BigDecimal amountWithScale = amount.setScale(AMOUNT_SCALE, ROUNDING_MODE);

        // Find an Income account for the credit side
        Account incomeAccount = accountRepository.findByAccountType(AccountType.INCOME).stream()
                .findFirst()
                .orElseThrow(() -> new IllegalStateException("No Income account configured. Please create an income account first."));

        // Create journal entry with lines
        String journalNumber = "JE-" + generateTransactionNumber();
        JournalEntry entry = journalEntryService.createEntry(journalNumber, description != null ? description.trim() : "Income entry",
                referenceType, referenceId);

        JournalEntryLine debitLine = new JournalEntryLine();
        debitLine.setDebitAmount(amountWithScale);
        debitLine.setCreditAmount(BigDecimal.ZERO);
        debitLine.setAccount(account);
        entry.addLine(debitLine);

        JournalEntryLine creditLine = new JournalEntryLine();
        creditLine.setDebitAmount(BigDecimal.ZERO);
        creditLine.setCreditAmount(amountWithScale);
        creditLine.setAccount(incomeAccount);
        entry.addLine(creditLine);

        journalEntryRepository.save(entry);

        // Post the journal entry (atomically updates account balances)
        journalEntryService.postEntry(entry.getId());

        // Save the financial transaction after posting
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

        // Duplicate prevention
        if (referenceType != null && referenceId != null) {
            List<JournalEntry> existing = journalEntryRepository.findByReferenceTypeAndReferenceId(referenceType, referenceId);
            if (!existing.isEmpty()) {
                throw new IllegalArgumentException("A journal entry already exists for this reference");
            }
        }

        BigDecimal amountWithScale = amount.setScale(AMOUNT_SCALE, ROUNDING_MODE);

        // Find an Expense account for the debit side
        Account expenseAccount = accountRepository.findByAccountType(AccountType.EXPENSE).stream()
                .findFirst()
                .orElseThrow(() -> new IllegalStateException("No Expense account configured. Please create an expense account first."));

        // Create journal entry with lines
        String journalNumber = "JE-" + generateTransactionNumber();
        JournalEntry entry = journalEntryService.createEntry(journalNumber, description != null ? description.trim() : "Expense entry",
                referenceType, referenceId);

        JournalEntryLine debitLine = new JournalEntryLine();
        debitLine.setDebitAmount(amountWithScale);
        debitLine.setCreditAmount(BigDecimal.ZERO);
        debitLine.setAccount(expenseAccount);
        entry.addLine(debitLine);

        JournalEntryLine creditLine = new JournalEntryLine();
        creditLine.setDebitAmount(BigDecimal.ZERO);
        creditLine.setCreditAmount(amountWithScale);
        creditLine.setAccount(account);
        entry.addLine(creditLine);

        journalEntryRepository.save(entry);

        // Post the journal entry (atomically updates account balances)
        journalEntryService.postEntry(entry.getId());

        // Save the financial transaction after posting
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

        BigDecimal amountWithScale = amount.setScale(AMOUNT_SCALE, ROUNDING_MODE);

        // Create journal entry with lines
        String journalNumber = "JE-" + generateTransactionNumber();
        JournalEntry entry = journalEntryService.createEntry(journalNumber, description != null ? description.trim() : "Transfer entry",
                TransactionType.TRANSFER, fromAccountId);

        JournalEntryLine debitLine = new JournalEntryLine();
        debitLine.setDebitAmount(amountWithScale);
        debitLine.setCreditAmount(BigDecimal.ZERO);
        debitLine.setAccount(toAccount);
        entry.addLine(debitLine);

        JournalEntryLine creditLine = new JournalEntryLine();
        creditLine.setDebitAmount(BigDecimal.ZERO);
        creditLine.setCreditAmount(amountWithScale);
        creditLine.setAccount(fromAccount);
        entry.addLine(creditLine);

        journalEntryRepository.save(entry);

        // Post the journal entry (atomically updates account balances)
        journalEntryService.postEntry(entry.getId());

        // Save the financial transaction after posting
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

        return transaction;
    }

    @Override
    @Transactional(readOnly = true)
    public FinancialTransaction getTransactionById(Long id) {
        FinancialTransaction transaction = transactionRepository.findById(id)
                .orElseThrow(() -> ResourceNotFoundException.of("FinancialTransaction", "id", id));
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
        return "TXN-" + System.currentTimeMillis();
    }
}