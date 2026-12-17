package com.ricemill.management.accounting.controller;

import com.ricemill.management.accounting.entity.FinancialTransaction;
import com.ricemill.management.accounting.enums.PaymentMethod;
import com.ricemill.management.accounting.enums.TransactionType;
import com.ricemill.management.accounting.service.FinancialTransactionService;
import com.ricemill.management.common.response.ApiResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

@RestController
@RequestMapping("/api/v1/accounting/transactions")
@RequiredArgsConstructor
public class FinancialTransactionController {

    private final FinancialTransactionService transactionService;

    @PostMapping("/income")
    public ResponseEntity<ApiResponse<FinancialTransaction>> recordIncome(
            @RequestParam Long accountId,
            @RequestParam BigDecimal amount,
            @RequestParam String description,
            @RequestParam(required = false) PaymentMethod paymentMethod,
            @RequestParam(required = false) String notes,
            @RequestParam(required = false) Long referenceId,
            @RequestParam(required = false) TransactionType referenceType) {
        FinancialTransaction transaction = transactionService.recordIncome(
                accountId, amount, description, paymentMethod, notes, referenceId, referenceType);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.success(HttpStatus.CREATED, "Income recorded successfully", transaction));
    }

    @PostMapping("/expense")
    public ResponseEntity<ApiResponse<FinancialTransaction>> recordExpense(
            @RequestParam Long accountId,
            @RequestParam BigDecimal amount,
            @RequestParam String description,
            @RequestParam(required = false) PaymentMethod paymentMethod,
            @RequestParam(required = false) String notes,
            @RequestParam(required = false) Long referenceId,
            @RequestParam(required = false) TransactionType referenceType) {
        FinancialTransaction transaction = transactionService.recordExpense(
                accountId, amount, description, paymentMethod, notes, referenceId, referenceType);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.success(HttpStatus.CREATED, "Expense recorded successfully", transaction));
    }

    @PostMapping("/transfer")
    public ResponseEntity<ApiResponse<FinancialTransaction>> recordTransfer(
            @RequestParam Long fromAccountId,
            @RequestParam Long toAccountId,
            @RequestParam BigDecimal amount,
            @RequestParam(required = false) PaymentMethod paymentMethod,
            @RequestParam(required = false) String description,
            @RequestParam(required = false) String notes) {

        FinancialTransaction transaction = transactionService.recordTransfer(
                fromAccountId, toAccountId, amount, paymentMethod, description, notes);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.success(HttpStatus.CREATED, "Transfer recorded successfully", transaction));
    }

    @GetMapping
    public ResponseEntity<ApiResponse<List<FinancialTransaction>>> getAllTransactions() {
        List<FinancialTransaction> transactions = transactionService.getAllTransactions();
        return ResponseEntity.ok(ApiResponse.success(HttpStatus.OK, "Transactions retrieved successfully", transactions));
    }

    @GetMapping("/{id}")
    public ResponseEntity<ApiResponse<FinancialTransaction>> getTransactionById(@PathVariable Long id) {
        FinancialTransaction transaction = transactionService.getTransactionById(id);
        return ResponseEntity.ok(ApiResponse.success(HttpStatus.OK, "Transaction retrieved successfully", transaction));
    }

    @GetMapping("/type/{type}")
    public ResponseEntity<ApiResponse<List<FinancialTransaction>>> filterByType(@PathVariable TransactionType type) {
        List<FinancialTransaction> transactions = transactionService.filterByType(type);
        return ResponseEntity.ok(ApiResponse.success(HttpStatus.OK, "Transactions filtered by type successfully", transactions));
    }

    @GetMapping("/account/{accountId}")
    public ResponseEntity<ApiResponse<List<FinancialTransaction>>> filterByAccount(@PathVariable Long accountId) {
        List<FinancialTransaction> transactions = transactionService.filterByAccount(accountId);
        return ResponseEntity.ok(ApiResponse.success(HttpStatus.OK, "Transactions filtered by account successfully", transactions));
    }

    @GetMapping("/date-range")
    public ResponseEntity<ApiResponse<List<FinancialTransaction>>> filterByDateRange(
            @RequestParam("startDate") String startDateStr,
            @RequestParam("endDate") String endDateStr) {

        LocalDateTime startDate = LocalDateTime.parse(startDateStr);
        LocalDateTime endDate = LocalDateTime.parse(endDateStr);
        List<FinancialTransaction> transactions = transactionService.filterByDateRange(startDate, endDate);
        return ResponseEntity.ok(ApiResponse.success(HttpStatus.OK, "Transactions filtered by date range successfully", transactions));
    }

    @GetMapping("/payment-method/{method}")
    public ResponseEntity<ApiResponse<List<FinancialTransaction>>> filterByPaymentMethod(@PathVariable PaymentMethod method) {
        List<FinancialTransaction> transactions = transactionService.filterByPaymentMethod(method);
        return ResponseEntity.ok(ApiResponse.success(HttpStatus.OK, "Transactions filtered by payment method successfully", transactions));
    }

    @GetMapping("/search")
    public ResponseEntity<ApiResponse<List<FinancialTransaction>>> searchTransactions(@RequestParam String keyword) {
        List<FinancialTransaction> transactions = transactionService.searchTransactions(keyword);
        return ResponseEntity.ok(ApiResponse.success(HttpStatus.OK, "Transactions searched successfully", transactions));
    }
}