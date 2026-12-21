package com.ricemill.management.accounting.service.report.impl;

import com.ricemill.management.accounting.dto.report.ProfitLossDTO;
import com.ricemill.management.accounting.entity.*;
import com.ricemill.management.accounting.enums.*;
import com.ricemill.management.accounting.repository.*;
import com.ricemill.management.customer.repository.CustomerRepository;
import com.ricemill.management.procurement.repository.ProcurementRepository;
import com.ricemill.management.accounting.service.report.AccountingReportService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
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
    private final CustomerRepository customerRepository;
    private final ProcurementRepository procurementRepository;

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
        // Trial Balance: list of account balances calculated from journal entry lines
        // For each active account, sum debits and credits from posted entries
        List<Account> accounts = accountRepository.findByIsActiveTrueOrderByAccountCodeAsc();
        List<Object[]> trialBalance = accounts.stream()
                .map(account -> {
                    // Calculate balance from journal lines
                    BigDecimal totalDebit = BigDecimal.ZERO;
                    BigDecimal totalCredit = BigDecimal.ZERO;

                    // Opening balance treatment: opening balance is always included as a base.
                    // Asset/Expense accounts carry a debit normal balance; Liability/Equity/Income
                    // accounts carry a credit normal balance.
                    BigDecimal opening = account.getOpeningBalance() != null ? account.getOpeningBalance() : BigDecimal.ZERO;
                    boolean isDebitNormal = account.getAccountType() == AccountType.ASSET
                            || account.getAccountType() == AccountType.EXPENSE;
                    if (isDebitNormal) {
                        totalDebit = totalDebit.add(opening);
                    } else {
                        totalCredit = totalCredit.add(opening);
                    }

                    // Get posted journal entries within the requested date range
                    LocalDateTime startDt = startDate != null ? startDate.toLocalDate().atStartOfDay() : null;
                    LocalDateTime endDt = endDate != null ? endDate.toLocalDate().atTime(23, 59, 59) : null;

                    List<JournalEntry> entries;
                    if (startDt != null && endDt != null) {
                        entries = journalEntryRepository.findByStatusAndTransactionDateBetween(JournalEntry.Status.POSTED, startDt, endDt);
                    } else {
                        entries = journalEntryRepository.findByStatusOrderByTransactionDateDesc(JournalEntry.Status.POSTED);
                    }

                    for (JournalEntry entry : entries) {
                        for (JournalEntryLine line : entry.getLines()) {
                            if (line.getAccount().getId().equals(account.getId())) {
                                if (line.getDebitAmount() != null) {
                                    totalDebit = totalDebit.add(line.getDebitAmount());
                                }
                                if (line.getCreditAmount() != null) {
                                    totalCredit = totalCredit.add(line.getCreditAmount());
                                }
                            }
                        }
                    }

                    // Net balance = totalDebit - totalCredit
                    BigDecimal balance = totalDebit.subtract(totalCredit).setScale(AMOUNT_SCALE, RoundingMode.HALF_UP);
                    return new Object[]{
                            account.getAccountCode(),
                            account.getAccountName(),
                            account.getAccountType(),
                            balance != null ? balance : BigDecimal.ZERO
                    };
                })
                .collect(Collectors.toList());

        return trialBalance;
    }

    @Override
    public List<Object[]> getTrialBalanceByDate(LocalDate date) {
        LocalDate targetDate = date != null ? date : LocalDate.now();
        LocalDateTime cutoff = targetDate.atStartOfDay();
        List<JournalEntry> entries = journalEntryRepository.findByStatusAndTransactionDateBefore(JournalEntry.Status.POSTED, cutoff);
        List<Account> accounts = accountRepository.findByIsActiveTrueOrderByAccountCodeAsc();
        List<Object[]> trialBalance = accounts.stream()
                .map(account -> {
                    BigDecimal totalDebit = BigDecimal.ZERO;
                    BigDecimal totalCredit = BigDecimal.ZERO;
                    // Opening balance treatment (see getTrialBalance)
                    BigDecimal opening = account.getOpeningBalance() != null ? account.getOpeningBalance() : BigDecimal.ZERO;
                    boolean isDebitNormal = account.getAccountType() == AccountType.ASSET
                            || account.getAccountType() == AccountType.EXPENSE;
                    if (isDebitNormal) {
                        totalDebit = totalDebit.add(opening);
                    } else {
                        totalCredit = totalCredit.add(opening);
                    }
                    for (JournalEntry entry : entries) {
                        for (JournalEntryLine line : entry.getLines()) {
                            if (line.getAccount().getId().equals(account.getId())) {
                                if (line.getDebitAmount() != null) {
                                    totalDebit = totalDebit.add(line.getDebitAmount());
                                }
                                if (line.getCreditAmount() != null) {
                                    totalCredit = totalCredit.add(line.getCreditAmount());
                                }
                            }
                        }
                    }
                    BigDecimal balance = totalDebit.subtract(totalCredit).setScale(AMOUNT_SCALE, RoundingMode.HALF_UP);
                    return new Object[]{
                            account.getAccountCode(),
                            account.getAccountName(),
                            account.getAccountType(),
                            balance != null ? balance : BigDecimal.ZERO
                    };
                })
                .collect(Collectors.toList());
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
        // Accounts Receivable = sum of all active customer outstanding balances
        List<com.ricemill.management.customer.entity.Customer> customers = customerRepository.findByActiveTrue();
        BigDecimal totalReceivable = BigDecimal.ZERO;
        for (com.ricemill.management.customer.entity.Customer customer : customers) {
            if (customer.getOutstandingBalance() != null) {
                totalReceivable = totalReceivable.add(customer.getOutstandingBalance());
            }
        }
        return totalReceivable.setScale(AMOUNT_SCALE, RoundingMode.HALF_UP);
    }

    @Override
    public BigDecimal getAccountsPayable() {
        // Accounts Payable = sum of all procurement balance amounts
        List<com.ricemill.management.procurement.entity.Procurement> procurements = procurementRepository.findByActiveTrue();
        BigDecimal totalPayable = BigDecimal.ZERO;
        for (com.ricemill.management.procurement.entity.Procurement procurement : procurements) {
            if (procurement.getBalanceAmount() != null) {
                totalPayable = totalPayable.add(procurement.getBalanceAmount());
            }
        }
        return totalPayable.setScale(AMOUNT_SCALE, RoundingMode.HALF_UP);
    }
}