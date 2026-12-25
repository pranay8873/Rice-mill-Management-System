package com.ricemill.management.accounting.service.report;

import com.ricemill.management.accounting.dto.report.ProfitLossDTO;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

/** Service for accounting reports */
public interface AccountingReportService {

    /** Get Profit & Loss statement */
    ProfitLossDTO getProfitLossStatement(LocalDateTime startDate, LocalDateTime endDate);

    /** Get Income summary */
    BigDecimal getIncomeSummary(LocalDateTime startDate, LocalDateTime endDate);

    /** Get Expense summary */
    BigDecimal getExpenseSummary(LocalDateTime startDate, LocalDateTime endDate);

    /** Get Cash flow summary */
    BigDecimal getCashFlowSummary(LocalDateTime startDate, LocalDateTime endDate);

    /** Get Trial Balance - calculated from posted journal entry lines as of date */
    List<Object[]> getTrialBalance(LocalDateTime startDate, LocalDateTime endDate);

    /** Get Trial Balance by account as of specific date from journal lines */
    List<Object[]> getTrialBalanceByDate(LocalDate date);

    /** Get Account balance report */
    List<Object[]> getAccountBalanceReport();

    /** Get Journal Entry report */
    List<Object[]> getJournalEntryReport(LocalDateTime startDate, LocalDateTime endDate);

    /** Get Accounts Receivable - sum of all active customer outstanding balances (subledger total) */
    BigDecimal getAccountsReceivable();

    /** Get Accounts Payable - sum of all procurement balance amounts (subledger total) */
    BigDecimal getAccountsPayable();

    /** Get AR subledger total and GL control account (AR-001) balance for reconciliation */
    BigDecimal[] getAccountsReceivableReconciliation();

    /** Get AP subledger total and GL control account (AP-001) balance for reconciliation */
    BigDecimal[] getAccountsPayableReconciliation();
}