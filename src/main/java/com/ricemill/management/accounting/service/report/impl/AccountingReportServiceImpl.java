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
        // Use posted journal entries as source of truth
        BigDecimal totalIncome = BigDecimal.ZERO;
        BigDecimal totalExpenses = BigDecimal.ZERO;

        List<JournalEntry> entries;
        if (startDate != null && endDate != null) {
            LocalDateTime startDt = startDate.toLocalDate().atStartOfDay();
            LocalDateTime endDt = endDate.toLocalDate().atTime(23, 59, 59);
            entries = journalEntryRepository.findByStatusAndTransactionDateBetween(JournalEntry.Status.POSTED, startDt, endDt);
        } else {
            entries = journalEntryRepository.findByStatusOrderByTransactionDateDesc(JournalEntry.Status.POSTED);
        }

        for (JournalEntry entry : entries) {
            for (JournalEntryLine line : entry.getLines()) {
                Account account = line.getAccount();
                if (account == null) continue;
                BigDecimal debit = line.getDebitAmount() != null ? line.getDebitAmount() : BigDecimal.ZERO;
                BigDecimal credit = line.getCreditAmount() != null ? line.getCreditAmount() : BigDecimal.ZERO;

                if (account.getAccountType() == AccountType.INCOME) {
                    totalIncome = totalIncome.add(credit).subtract(debit);
                } else if (account.getAccountType() == AccountType.EXPENSE) {
                    totalExpenses = totalExpenses.add(debit).subtract(credit);
                }
            }
        }

        BigDecimal netProfit = totalIncome.subtract(totalExpenses);
        BigDecimal grossProfit = totalIncome;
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
        BigDecimal totalIncome = BigDecimal.ZERO;

        List<JournalEntry> entries;
        if (startDate != null && endDate != null) {
            LocalDateTime startDt = startDate.toLocalDate().atStartOfDay();
            LocalDateTime endDt = endDate.toLocalDate().atTime(23, 59, 59);
            entries = journalEntryRepository.findByStatusAndTransactionDateBetween(JournalEntry.Status.POSTED, startDt, endDt);
        } else {
            entries = journalEntryRepository.findByStatusOrderByTransactionDateDesc(JournalEntry.Status.POSTED);
        }

        for (JournalEntry entry : entries) {
            for (JournalEntryLine line : entry.getLines()) {
                Account account = line.getAccount();
                if (account != null && account.getAccountType() == AccountType.INCOME) {
                    BigDecimal credit = line.getCreditAmount() != null ? line.getCreditAmount() : BigDecimal.ZERO;
                    BigDecimal debit = line.getDebitAmount() != null ? line.getDebitAmount() : BigDecimal.ZERO;
                    totalIncome = totalIncome.add(credit).subtract(debit);
                }
            }
        }

        return totalIncome.setScale(AMOUNT_SCALE, RoundingMode.HALF_UP);
    }

    @Override
    public BigDecimal getExpenseSummary(LocalDateTime startDate, LocalDateTime endDate) {
        BigDecimal totalExpenses = BigDecimal.ZERO;

        List<JournalEntry> entries;
        if (startDate != null && endDate != null) {
            LocalDateTime startDt = startDate.toLocalDate().atStartOfDay();
            LocalDateTime endDt = endDate.toLocalDate().atTime(23, 59, 59);
            entries = journalEntryRepository.findByStatusAndTransactionDateBetween(JournalEntry.Status.POSTED, startDt, endDt);
        } else {
            entries = journalEntryRepository.findByStatusOrderByTransactionDateDesc(JournalEntry.Status.POSTED);
        }

        for (JournalEntry entry : entries) {
            for (JournalEntryLine line : entry.getLines()) {
                Account account = line.getAccount();
                if (account != null && account.getAccountType() == AccountType.EXPENSE) {
                    BigDecimal debit = line.getDebitAmount() != null ? line.getDebitAmount() : BigDecimal.ZERO;
                    BigDecimal credit = line.getCreditAmount() != null ? line.getCreditAmount() : BigDecimal.ZERO;
                    totalExpenses = totalExpenses.add(debit).subtract(credit);
                }
            }
        }

        return totalExpenses.setScale(AMOUNT_SCALE, RoundingMode.HALF_UP);
    }

    @Override
    public BigDecimal getCashFlowSummary(LocalDateTime startDate, LocalDateTime endDate) {
        // Cash flow = income - expenses (based on posted journal entries)
        BigDecimal income = getIncomeSummary(startDate, endDate);
        BigDecimal expenses = getExpenseSummary(startDate, endDate);
        return income.subtract(expenses).setScale(AMOUNT_SCALE, RoundingMode.HALF_UP);
    }

    @Override
    public List<Object[]> getTrialBalance(LocalDateTime startDate, LocalDateTime endDate) {
        // Trial Balance: list of account balances calculated from posted journal entry lines
        List<Account> accounts = accountRepository.findByIsActiveTrueOrderByAccountCodeAsc();
        List<Object[]> trialBalance = accounts.stream()
                .map(account -> {
                    BigDecimal totalDebit = BigDecimal.ZERO;
                    BigDecimal totalCredit = BigDecimal.ZERO;

                    // Opening balance treatment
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
        // Account balance report should reconcile with journal entries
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
        // This should reconcile with the AR control account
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
        // This should reconcile with the AP control account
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