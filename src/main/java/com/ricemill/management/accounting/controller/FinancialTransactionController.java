package com.ricemill.management.accounting.controller;

import com.ricemill.management.accounting.dto.response.FinancialTransactionResponseDTO;
import com.ricemill.management.accounting.entity.FinancialTransaction;
import com.ricemill.management.accounting.enums.PaymentMethod;
import com.ricemill.management.accounting.enums.TransactionType;
import com.ricemill.management.accounting.mapper.FinancialTransactionMapper;
import com.ricemill.management.accounting.service.FinancialTransactionService;
import com.ricemill.management.common.response.ApiResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.stream.Collectors;

@RestController
@RequestMapping("/api/v1/accounting/transactions")
@RequiredArgsConstructor
@PreAuthorize("hasAnyRole('ADMIN', 'ACCOUNTANT', 'MANAGER')")
public class FinancialTransactionController {

    private final FinancialTransactionService transactionService;
    private final FinancialTransactionMapper transactionMapper;

    @PostMapping("/income")
    @PreAuthorize("hasAnyRole('ADMIN', 'ACCOUNTANT')")
    public ResponseEntity<ApiResponse<FinancialTransactionResponseDTO>> recordIncome(
            @RequestParam Long accountId,
            @RequestParam BigDecimal amount,
            @RequestParam String description,
            @RequestParam(required = false) PaymentMethod paymentMethod,
            @RequestParam(required = false) String notes,
            @RequestParam(required = false) Long referenceId,
            @RequestParam(required = false) TransactionType referenceType) {

        FinancialTransaction transaction = transactionService.recordIncome(
                accountId, amount, description, paymentMethod, notes, referenceId, referenceType);
        FinancialTransactionResponseDTO dto = transactionMapper.toResponse(transaction);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.success(HttpStatus.CREATED, "Income recorded successfully", dto));
    }

    @PostMapping("/expense")
    @PreAuthorize("hasAnyRole('ADMIN', 'ACCOUNTANT')")
    public ResponseEntity<ApiResponse<FinancialTransactionResponseDTO>> recordExpense(
            @RequestParam Long accountId,
            @RequestParam BigDecimal amount,
            @RequestParam String description,
            @RequestParam(required = false) PaymentMethod paymentMethod,
            @RequestParam(required = false) String notes,
            @RequestParam(required = false) Long referenceId,
            @RequestParam(required = false) TransactionType referenceType) {

        FinancialTransaction transaction = transactionService.recordExpense(
                accountId, amount, description, paymentMethod, notes, referenceId, referenceType);
        FinancialTransactionResponseDTO dto = transactionMapper.toResponse(transaction);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.success(HttpStatus.CREATED, "Expense recorded successfully", dto));
    }

    @PostMapping("/transfer")
    @PreAuthorize("hasAnyRole('ADMIN', 'ACCOUNTANT')")
    public ResponseEntity<ApiResponse<FinancialTransactionResponseDTO>> recordTransfer(
            @RequestParam Long fromAccountId,
            @RequestParam Long toAccountId,
            @RequestParam BigDecimal amount,
            @RequestParam(required = false) PaymentMethod paymentMethod,
            @RequestParam(required = false) String description,
            @RequestParam(required = false) String notes) {

        FinancialTransaction transaction = transactionService.recordTransfer(
                fromAccountId, toAccountId, amount, paymentMethod, description, notes);
        FinancialTransactionResponseDTO dto = transactionMapper.toResponse(transaction);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.success(HttpStatus.CREATED, "Transfer recorded successfully", dto));
    }

    @GetMapping
    public ResponseEntity<ApiResponse<List<FinancialTransactionResponseDTO>>> getAllTransactions() {
        List<FinancialTransaction> transactions = transactionService.getAllTransactions();
        List<FinancialTransactionResponseDTO> dtos = transactions.stream()
                .map(transactionMapper::toResponse)
                .collect(Collectors.toList());
        return ResponseEntity.ok(ApiResponse.success(HttpStatus.OK, "Transactions retrieved successfully", dtos));
    }

    @GetMapping("/{id}")
    public ResponseEntity<ApiResponse<FinancialTransactionResponseDTO>> getTransactionById(@PathVariable Long id) {
        FinancialTransaction transaction = transactionService.getTransactionById(id);
        FinancialTransactionResponseDTO dto = transactionMapper.toResponse(transaction);
        return ResponseEntity.ok(ApiResponse.success(HttpStatus.OK, "Transaction retrieved successfully", dto));
    }

    @GetMapping("/type/{type}")
    public ResponseEntity<ApiResponse<List<FinancialTransactionResponseDTO>>> filterByType(@PathVariable TransactionType type) {
        List<FinancialTransaction> transactions = transactionService.filterByType(type);
        List<FinancialTransactionResponseDTO> dtos = transactions.stream()
                .map(transactionMapper::toResponse)
                .collect(Collectors.toList());
        return ResponseEntity.ok(ApiResponse.success(HttpStatus.OK, "Transactions filtered by type successfully", dtos));
    }

    @GetMapping("/account/{accountId}")
    public ResponseEntity<ApiResponse<List<FinancialTransactionResponseDTO>>> filterByAccount(@PathVariable Long accountId) {
        List<FinancialTransaction> transactions = transactionService.filterByAccount(accountId);
        List<FinancialTransactionResponseDTO> dtos = transactions.stream()
                .map(transactionMapper::toResponse)
                .collect(Collectors.toList());
        return ResponseEntity.ok(ApiResponse.success(HttpStatus.OK, "Transactions filtered by account successfully", dtos));
    }

    @GetMapping("/date-range")
    public ResponseEntity<ApiResponse<List<FinancialTransactionResponseDTO>>> filterByDateRange(
            @RequestParam("startDate") String startDateStr,
            @RequestParam("endDate") String endDateStr) {

        LocalDateTime startDate;
        LocalDateTime endDate;

        // Try parsing as date-time first (yyyy-MM-ddTHH:mm:ss)
        try {
            startDate = LocalDateTime.parse(startDateStr);
            endDate = LocalDateTime.parse(endDateStr);
        } catch (Exception e) {
            // Try parsing as date-only (yyyy-MM-dd)
            LocalDate startLocalDate;
            LocalDate endLocalDate;
            try {
                startLocalDate = LocalDate.parse(startDateStr, DateTimeFormatter.ISO_LOCAL_DATE);
                endLocalDate = LocalDate.parse(endDateStr, DateTimeFormatter.ISO_LOCAL_DATE);
                // Convert date-only to LocalDateTime: start at start of day, end at end of day
                startDate = startLocalDate.atStartOfDay();
                endDate = endLocalDate.atTime(LocalTime.MAX);
            } catch (Exception ex) {
                // Invalid date format
                return ResponseEntity.status(HttpStatus.BAD_REQUEST)
                .body(ApiResponse.success(HttpStatus.BAD_REQUEST,
                        "Invalid date format. Use yyyy-MM-dd or yyyy-MM-ddTHH:mm:ss", null));
            }
        }

        List<FinancialTransaction> transactions = transactionService.filterByDateRange(startDate, endDate);
        List<FinancialTransactionResponseDTO> dtos = transactions.stream()
                .map(transactionMapper::toResponse)
                .collect(Collectors.toList());
        return ResponseEntity.ok(ApiResponse.success(HttpStatus.OK,
                "Transactions filtered by date range successfully", dtos));
    }

    @GetMapping("/payment-method/{method}")
    public ResponseEntity<ApiResponse<List<FinancialTransactionResponseDTO>>> filterByPaymentMethod(@PathVariable PaymentMethod method) {
        List<FinancialTransaction> transactions = transactionService.filterByPaymentMethod(method);
        List<FinancialTransactionResponseDTO> dtos = transactions.stream()
                .map(transactionMapper::toResponse)
                .collect(Collectors.toList());
        return ResponseEntity.ok(ApiResponse.success(HttpStatus.OK,
                "Transactions filtered by payment method successfully", dtos));
    }

    @GetMapping("/search")
    public ResponseEntity<ApiResponse<List<FinancialTransactionResponseDTO>>> searchTransactions(@RequestParam String keyword) {
        List<FinancialTransaction> transactions = transactionService.searchTransactions(keyword);
        List<FinancialTransactionResponseDTO> dtos = transactions.stream()
                .map(transactionMapper::toResponse)
                .collect(Collectors.toList());
        return ResponseEntity.ok(ApiResponse.success(HttpStatus.OK,
                "Transactions searched successfully", dtos));
    }
}