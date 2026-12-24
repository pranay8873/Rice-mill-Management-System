package com.ricemill.management.accounting.service.impl;

import com.ricemill.management.accounting.entity.Expense;
import com.ricemill.management.accounting.entity.JournalEntry;
import com.ricemill.management.accounting.entity.JournalEntryLine;
import com.ricemill.management.accounting.enums.ExpenseCategory;
import com.ricemill.management.accounting.enums.PaymentMethod;
import com.ricemill.management.accounting.enums.TransactionType;
import com.ricemill.management.accounting.entity.Account;
import com.ricemill.management.accounting.enums.AccountType;
import com.ricemill.management.accounting.repository.ExpenseRepository;
import com.ricemill.management.accounting.repository.AccountRepository;
import com.ricemill.management.accounting.repository.JournalEntryRepository;
import com.ricemill.management.accounting.service.ExpenseService;
import com.ricemill.management.common.exception.ResourceNotFoundException;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

@Service
public class ExpenseServiceImpl implements ExpenseService {

    private final ExpenseRepository expenseRepository;
    private final AccountRepository accountRepository;
    private final JournalEntryRepository journalEntryRepository;
    private final com.ricemill.management.accounting.service.JournalEntryService journalEntryService;

    public ExpenseServiceImpl(ExpenseRepository expenseRepository, AccountRepository accountRepository,
                             JournalEntryRepository journalEntryRepository,
                             com.ricemill.management.accounting.service.JournalEntryService journalEntryService) {
        this.expenseRepository = expenseRepository;
        this.accountRepository = accountRepository;
        this.journalEntryRepository = journalEntryRepository;
        this.journalEntryService = journalEntryService;
    }

    @Override
    public BigDecimal getExpenseAmount(Long id) {
        Expense expense = getExpenseById(id);
        return expense.getAmount();
    }

    @Override
    public Expense createExpense(ExpenseCategory category, BigDecimal amount, PaymentMethod paymentMethod,
                                 String description, String notes) {
        Expense expense = new Expense();
        expense.setExpenseNumber(generateExpenseNumber());
        expense.setExpenseDate(LocalDateTime.now());
        expense.setExpenseCategory(category);
        expense.setAmount(amount);
        expense.setPaymentMethod(paymentMethod != null ? paymentMethod : PaymentMethod.OTHER);
        expense.setDescription(description != null ? description.trim() : null);
        expense.setNotes(notes != null ? notes.trim() : null);
        expense.setPosted(false);
        expense = expenseRepository.save(expense);
        return expense;
    }

    @Override
    @Transactional(readOnly = true)
    public List<Expense> getAllExpenses() {
        return expenseRepository.findAllByOrderByExpenseDateDesc();
    }

    @Override
    @Transactional(readOnly = true)
    public Expense getExpenseById(Long id) {
        return expenseRepository.findById(id)
                .orElseThrow(() -> ResourceNotFoundException.of("Expense", "id", id));
    }

    @Override
    @Transactional
    public Expense updateExpense(Long id, ExpenseCategory category, BigDecimal amount,
                                 PaymentMethod paymentMethod, String description, String notes) {
        Expense expense = getExpenseById(id);
        expense.setExpenseCategory(category);
        expense.setAmount(amount);
        expense.setPaymentMethod(paymentMethod != null ? paymentMethod : PaymentMethod.OTHER);
        expense.setDescription(description != null ? description.trim() : null);
        expense.setNotes(notes);
        return expenseRepository.save(expense);
    }

    @Override
    @Transactional
    public void postExpense(Long id) {
        Expense expense = getExpenseById(id);
        expense.setPosted(true);

        // Create journal entry for the posted expense
        String journalNumber = "JE-" + generateExpenseNumber();
        JournalEntry entry = new JournalEntry();
        entry.setJournalNumber(journalNumber);
        entry.setDescription("Posted expense: " + expense.getExpenseCategory());
        entry.setReferenceType(TransactionType.EXPENSE);
        entry.setReferenceId(expense.getId());
        entry.setStatus(JournalEntry.Status.DRAFT);

        BigDecimal amount = expense.getAmount();
        BigDecimal amountWithScale = amount.setScale(2, RoundingMode.HALF_UP);

        // For posted expense: debit Expense account, credit Cash/Asset account
        // Find an Expense account for debit
        Account expenseAccount = accountRepository.findByAccountType(AccountType.EXPENSE).stream()
                .findFirst()
                .orElseThrow(() -> new IllegalStateException("No Expense account configured."));

        // Find a Cash/Asset account for credit
        Account cashAccount = accountRepository.findByAccountType(AccountType.ASSET).stream()
                .findFirst()
                .orElseGet(() -> accountRepository.findByIsActiveTrueOrderByAccountCodeAsc().stream().findFirst()
                        .orElse(null));

        if (cashAccount == null) {
            throw new IllegalStateException("No Cash/Asset account configured.");
        }

        JournalEntryLine debitLine = new JournalEntryLine();
        debitLine.setDebitAmount(amountWithScale);
        debitLine.setCreditAmount(BigDecimal.ZERO);
        debitLine.setAccount(expenseAccount);

        JournalEntryLine creditLine = new JournalEntryLine();
        creditLine.setDebitAmount(BigDecimal.ZERO);
        creditLine.setCreditAmount(amountWithScale);
        creditLine.setAccount(cashAccount);

        entry.addLine(debitLine);
        entry.addLine(creditLine);

        entry = journalEntryRepository.save(entry);
        // Post the journal entry to update account balances
        if (entry.getLines() != null && !entry.getLines().isEmpty() && entry.isBalanced()) {
            journalEntryService.postEntry(entry.getId());
        }
        expense.setPosted(true);
        expenseRepository.save(expense);
    }

    @Override
    @Transactional(readOnly = true)
    public List<Expense> filterByCategory(ExpenseCategory category) {
        return expenseRepository.findByExpenseCategoryOrderByExpenseDateDesc(category);
    }

    @Override
    @Transactional(readOnly = true)
    public List<Expense> filterByDateRange(LocalDateTime startDate, LocalDateTime endDate) {
        return expenseRepository.findByExpenseDateBetweenOrderByExpenseDateDesc(startDate, endDate);
    }

    @Override
    @Transactional(readOnly = true)
    public List<Expense> filterByPaymentMethod(PaymentMethod method) {
        // Note: This requires adding paymentMethod field to Expense entity if needed
        // For now return all expenses and filter in memory, or we can skip this
        return expenseRepository.findAllByOrderByExpenseDateDesc().stream()
                .filter(e -> e.getPaymentMethod() != null && e.getPaymentMethod().equals(method))
                .toList();
    }

    @Override
    @Transactional(readOnly = true)
    public List<Expense> searchExpenses(String keyword) {
        if (keyword == null || keyword.isBlank()) {
            return getAllExpenses();
        }
        return expenseRepository.findByDescriptionContaining(keyword);
    }

    @Override
    @Transactional(readOnly = true)
    public Boolean isExpensePosted(Long id) {
        Expense expense = getExpenseById(id);
        return expense.getPosted();
    }

    private String generateExpenseNumber() {
        return "EXP-" + System.currentTimeMillis();
    }
}