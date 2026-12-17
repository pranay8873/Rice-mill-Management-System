package com.ricemill.management.accounting.service.report.impl;

import com.ricemill.management.accounting.dto.report.ProfitLossDTO;
import com.ricemill.management.accounting.entity.*;
import com.ricemill.management.accounting.enums.*;
import com.ricemill.management.accounting.repository.*;
import com.ricemill.management.accounting.service.report.AccountingReportService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.util.List;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class AccountingReportServiceImpl implements AccountingReportService {

    private static final int AMOUNT_SCALE = 2;

    private final AccountRepository accountRepository;
    private final FinancialTransactionRepository transactionRepository;
    private final JournalEntryRepository journalEntryRepository;
    private final JournalEntryLineRepository journalEntryLineRepository;
    private final ExpenseRepository expenseRepository;

    @Override
    public ProfitLossDTO getProfitLossStatement(LocalDateTime startDate, LocalDateTime endDate) {
        // Get income from FinancialTransaction INCOME type
        BigDecimal totalIncome = BigDecimal.ZERO;
        // Get expenses from Expense entity
        BigDecimal totalExpenses = BigDecimal.ZERO;

        if (startDate != null && endDate != null) {
            // Income transactions in date range
            List<FinancialTransaction> incomeTransactions = transactionRepository
                    .findByTransactionDateBetweenOrderByTransactionDateDesc(startDate, endDate);
            for (FinancialTransaction tx : incomeTransactions) {
                if (tx.getTransactionType() == TransactionType.INCOME) {
                    totalIncome = totalIncome.add(tx.getAmount());
                }
            }
            // Expenses in date range
            List<Expense> expenseTransactions = expenseRepository
                    .findByExpenseDateBetweenOrderByExpenseDateDesc(startDate, endDate);
            for (Expense exp : expenseTransactions) {
                totalExpenses = totalExpenses.add(exp.getAmount());
            }
        } else {
            // All income transactions
            List<FinancialTransaction> allIncome = transactionRepository.findByTransactionType(TransactionType.INCOME);
            for (FinancialTransaction tx : allIncome) {
                totalIncome = totalIncome.add(tx.getAmount());
            }
            // All expenses
            List<Expense> allExpenses = expenseRepository.findAllByOrderByExpenseDateDesc();
            for (Expense exp : allExpenses) {
                totalExpenses = totalExpenses.add(exp.getAmount());
            }
        }

        BigDecimal netProfit = totalIncome.subtract(totalExpenses);
        BigDecimal grossProfit = totalIncome; // Simplified
        BigDecimal operatingIncome = totalIncome;
        BigDecimal operatingExpenses = totalExpenses;

        return new ProfitLossDTO(
                totalIncome.setScale(AMOUNT_SCALE, RoundingMode.HALF_UP),
                totalExpenses.setScale(AMOUNT_SCALE, RoundingMode.HALF_UP),
                netProfit.setScale(AMOUNT_SCALE, RoundingMode.HALF_UP),
                grossProfit.setScale(AMOUNT_SCALE, RoundingMode.HALF_UP),
                operatingIncome.setScale(AMOUNT_SCALE, RoundingMode.HALF_UP),
                operatingExpenses.setScale(AMOUNT_SCALE, RoundingMode.HALF_UP)
        );
    }

    @Override
    public BigDecimal getIncomeSummary(LocalDateTime startDate, LocalDateTime endDate) {
        if (startDate != null && endDate != null) {
            List<FinancialTransaction> incomeTransactions = transactionRepository
                    .findByTransactionDateBetweenOrderByTransactionDateDesc(startDate, endDate);
            BigDecimal total = BigDecimal.ZERO;
            for (FinancialTransaction tx : incomeTransactions) {
                if (tx.getTransactionType() == TransactionType.INCOME) {
                    total = total.add(tx.getAmount());
                }
            }
            return total.setScale(AMOUNT_SCALE, RoundingMode.HALF_UP);
        }

        List<FinancialTransaction> allIncome = transactionRepository.findByTransactionType(TransactionType.INCOME);
        BigDecimal total = BigDecimal.ZERO;
        for (FinancialTransaction tx : allIncome) {
            total = total.add(tx.getAmount());
        }
        return total.setScale(AMOUNT_SCALE, RoundingMode.HALF_UP);
    }

    @Override
    public BigDecimal getExpenseSummary(LocalDateTime startDate, LocalDateTime endDate) {
        if (startDate != null && endDate != null) {
            List<Expense> expenses = expenseRepository.findByExpenseDateBetweenOrderByExpenseDateDesc(startDate, endDate);
            BigDecimal total = BigDecimal.ZERO;
            for (Expense exp : expenses) {
                total = total.add(exp.getAmount());
            }
            return total.setScale(AMOUNT_SCALE, RoundingMode.HALF_UP);
        }

        List<Expense> allExpenses = expenseRepository.findAllByOrderByExpenseDateDesc();
        BigDecimal total = BigDecimal.ZERO;
        for (Expense exp : allExpenses) {
            total = total.add(exp.getAmount());
        }
        return total.setScale(AMOUNT_SCALE, RoundingMode.HALF_UP);
    }

    @Override
    public BigDecimal getCashFlowSummary(LocalDateTime startDate, LocalDateTime endDate) {
        // Cash flow = income - expenses
        BigDecimal income = getIncomeSummary(startDate, endDate);
        BigDecimal expenses = getExpenseSummary(startDate, endDate);
        return income.subtract(expenses).setScale(AMOUNT_SCALE, RoundingMode.HALF_UP);
    }

    @Override
    public List<Object[]> getTrialBalance(LocalDateTime startDate, LocalDateTime endDate) {
        // Trial Balance: list of account balances
        List<Account> accounts = accountRepository.findByIsActiveTrueOrderByAccountCodeAsc();
        List<Object[]> trialBalance = accounts.stream()
                .map(account -> new Object[]{
                        account.getAccountCode(),
                        account.getAccountName(),
                        account.getAccountType(),
                        account.getCurrentBalance() != null ? account.getCurrentBalance().setScale(AMOUNT_SCALE, RoundingMode.HALF_UP) : BigDecimal.ZERO
                })
                .collect(Collectors.toList());

        // Add transactions in date range if specified
        if (startDate != null && endDate != null) {
            // Could add transaction details here
        }

        return trialBalance;
    }

    @Override
    public List<Object[]> getAccountBalanceReport() {
        List<Account> accounts = accountRepository.findByIsActiveTrueOrderByAccountCodeAsc();
        return accounts.stream()
                .map(account -> new Object[]{
                        account.getAccountCode(),
                        account.getAccountName(),
                        account.getAccountType(),
                        account.getCurrentBalance() != null ? account.getCurrentBalance().setScale(AMOUNT_SCALE, RoundingMode.HALF_UP) : BigDecimal.ZERO
                })
                .collect(Collectors.toList());
    }

    @Override
    public List<Object[]> getJournalEntryReport(LocalDateTime startDate, LocalDateTime endDate) {
        List<JournalEntry> entries;
        if (startDate != null && endDate != null) {
            entries = journalEntryRepository.findByTransactionDateBetweenOrderByTransactionDateDesc(startDate, endDate);
        } else {
            entries = journalEntryRepository.findAllByOrderByTransactionDateDesc();
        }

        return entries.stream()
                .map(entry -> new Object[]{
                        entry.getJournalNumber(),
                        entry.getTransactionDate(),
                        entry.getDescription(),
                        entry.getStatus(),
                        entry.getReferenceType(),
                        entry.getReferenceId()
                })
                .collect(Collectors.toList());
    }

    @Override
    public BigDecimal getAccountsReceivable() {
        // Accounts Receivable = outstanding customer balances
        // This would typically be derived from customer outstanding balances
        // For now, return total of expense/liability accounts or 0 as placeholder
        // TODO: Integrate with customer module for actual receivables
        return BigDecimal.ZERO;
    }

    @Override
    public BigDecimal getAccountsPayable() {
        // Accounts Payable = outstanding vendor/loan balances
        // For now, return total of liability accounts or 0 as placeholder
        // TODO: Integrate with procurement/vendor module for actual payables
        return BigDecimal.ZERO;
    }
}