package com.ricemill.management.reports.controller;

import com.ricemill.management.common.response.ApiResponse;
import com.ricemill.management.accounting.dto.report.ProfitLossDTO;
import com.ricemill.management.accounting.service.report.AccountingReportService;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

@RestController
@RequestMapping("/api/v1/reports")
public class AccountingReportController {

    private final AccountingReportService accountingReportService;

    public AccountingReportController(AccountingReportService accountingReportService) {
        this.accountingReportService = accountingReportService;
    }

    /** GET /api/v1/reports/accounting/profit-loss - Get Profit & Loss statement */
    @GetMapping("/accounting/profit-loss")
    public ResponseEntity<ApiResponse<ProfitLossDTO>> getProfitLossStatement(
            @RequestParam(required = false) String startDate,
            @RequestParam(required = false) String endDate) {
        LocalDateTime start = startDate != null ? LocalDateTime.parse(startDate) : null;
        LocalDateTime end = endDate != null ? LocalDateTime.parse(endDate) : null;
        ProfitLossDTO pl = accountingReportService.getProfitLossStatement(start, end);
        return ResponseEntity.ok(ApiResponse.success(HttpStatus.OK, "Profit & Loss statement retrieved successfully", pl));
    }

    /** GET /api/v1/reports/accounting/cash-flow - Get Cash flow summary */
    @GetMapping("/accounting/cash-flow")
    public ResponseEntity<ApiResponse<BigDecimal>> getCashFlowSummary(
            @RequestParam(required = false) String startDate,
            @RequestParam(required = false) String endDate) {
        LocalDateTime start = startDate != null ? LocalDateTime.parse(startDate) : null;
        LocalDateTime end = endDate != null ? LocalDateTime.parse(endDate) : null;
        BigDecimal cashFlow = accountingReportService.getCashFlowSummary(start, end);
        return ResponseEntity.ok(ApiResponse.success(HttpStatus.OK, "Cash flow summary retrieved successfully", cashFlow));
    }

    /** GET /api/v1/reports/accounting/trial-balance - Get Trial Balance */
    @GetMapping("/accounting/trial-balance")
    public ResponseEntity<ApiResponse<List<Object[]>>> getTrialBalance(
            @RequestParam(required = false) String startDate,
            @RequestParam(required = false) String endDate) {
        LocalDateTime start = startDate != null ? LocalDateTime.parse(startDate) : null;
        LocalDateTime end = endDate != null ? LocalDateTime.parse(endDate) : null;
        List<Object[]> trialBalance = accountingReportService.getTrialBalance(start, end);
        return ResponseEntity.ok(ApiResponse.success(HttpStatus.OK, "Trial Balance retrieved successfully", trialBalance));
    }

    /** GET /api/v1/reports/accounting/account-balance - Get Account balance report */
    @GetMapping("/accounting/account-balance")
    public ResponseEntity<ApiResponse<List<Object[]>>> getAccountBalanceReport() {
        List<Object[]> accountBalance = accountingReportService.getAccountBalanceReport();
        return ResponseEntity.ok(ApiResponse.success(HttpStatus.OK, "Account balance report retrieved successfully", accountBalance));
    }

    /** GET /api/v1/reports/accounting/journal-entry - Get Journal Entry report */
    @GetMapping("/accounting/journal-entry")
    public ResponseEntity<ApiResponse<List<Object[]>>> getJournalEntryReport(
            @RequestParam(required = false) String startDate,
            @RequestParam(required = false) String endDate) {
        LocalDateTime start = startDate != null ? LocalDateTime.parse(startDate) : null;
        LocalDateTime end = endDate != null ? LocalDateTime.parse(endDate) : null;
        List<Object[]> journalEntries = accountingReportService.getJournalEntryReport(start, end);
        return ResponseEntity.ok(ApiResponse.success(HttpStatus.OK, "Journal Entry report retrieved successfully", journalEntries));
    }

    /** GET /api/v1/reports/accounting/receivables - Get Accounts Receivable */
    @GetMapping("/accounting/receivables")
    public ResponseEntity<ApiResponse<BigDecimal>> getAccountsReceivable() {
        BigDecimal receivables = accountingReportService.getAccountsReceivable();
        return ResponseEntity.ok(ApiResponse.success(HttpStatus.OK, "Accounts Receivable retrieved successfully", receivables));
    }

    /** GET /api/v1/reports/accounting/payables - Get Accounts Payable */
    @GetMapping("/accounting/payables")
    public ResponseEntity<ApiResponse<BigDecimal>> getAccountsPayable() {
        BigDecimal payables = accountingReportService.getAccountsPayable();
        return ResponseEntity.ok(ApiResponse.success(HttpStatus.OK, "Accounts Payable retrieved successfully", payables));
    }
}