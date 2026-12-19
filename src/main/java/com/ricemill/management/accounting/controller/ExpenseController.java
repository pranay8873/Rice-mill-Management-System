package com.ricemill.management.accounting.controller;

import com.ricemill.management.accounting.entity.Expense;
import com.ricemill.management.accounting.enums.ExpenseCategory;
import com.ricemill.management.accounting.enums.PaymentMethod;
import com.ricemill.management.accounting.service.ExpenseService;
import com.ricemill.management.common.response.ApiResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

@RestController
@RequestMapping("/api/v1/accounting/expenses")
@RequiredArgsConstructor
@PreAuthorize("hasAnyRole('ADMIN', 'ACCOUNTANT', 'MANAGER')")
public class ExpenseController {

    private final ExpenseService expenseService;

    @PostMapping
    @PreAuthorize("hasAnyRole('ADMIN', 'ACCOUNTANT')")
    public ResponseEntity<ApiResponse<Expense>> createExpense(
            @RequestParam ExpenseCategory category,
            @RequestParam BigDecimal amount,
            @RequestParam(required = false) PaymentMethod paymentMethod,
            @RequestParam(required = false) String description,
            @RequestParam(required = false) String notes) {

        Expense expense = expenseService.createExpense(category, amount, paymentMethod, description, notes);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.success(HttpStatus.CREATED, "Expense created successfully", expense));
    }

    @GetMapping
    public ResponseEntity<ApiResponse<List<Expense>>> getAllExpenses() {
        List<Expense> expenses = expenseService.getAllExpenses();
        return ResponseEntity.ok(ApiResponse.success(HttpStatus.OK, "Expenses retrieved successfully", expenses));
    }

    @GetMapping("/{id}")
    public ResponseEntity<ApiResponse<Expense>> getExpenseById(@PathVariable Long id) {
        Expense expense = expenseService.getExpenseById(id);
        return ResponseEntity.ok(ApiResponse.success(HttpStatus.OK, "Expense retrieved successfully", expense));
    }

    @PutMapping("/{id}")
    @PreAuthorize("hasAnyRole('ADMIN', 'ACCOUNTANT')")
    public ResponseEntity<ApiResponse<Expense>> updateExpense(
            @PathVariable Long id,
            @RequestParam ExpenseCategory category,
            @RequestParam BigDecimal amount,
            @RequestParam(required = false) PaymentMethod paymentMethod,
            @RequestParam(required = false) String description,
            @RequestParam(required = false) String notes) {

        Expense expense = expenseService.updateExpense(id, category, amount, paymentMethod, description, notes);
        return ResponseEntity.ok(ApiResponse.success(HttpStatus.OK, "Expense updated successfully", expense));
    }

    @PatchMapping("/{id}/post")
    @PreAuthorize("hasAnyRole('ADMIN', 'ACCOUNTANT')")
    public ResponseEntity<ApiResponse<Expense>> postExpense(@PathVariable Long id) {
        expenseService.postExpense(id);
        Expense expense = expenseService.getExpenseById(id);
        return ResponseEntity.ok(ApiResponse.success(HttpStatus.OK, "Expense posted successfully", expense));
    }

    @GetMapping("/category/{category}")
    public ResponseEntity<ApiResponse<List<Expense>>> filterByCategory(@PathVariable ExpenseCategory category) {
        List<Expense> expenses = expenseService.filterByCategory(category);
        return ResponseEntity.ok(ApiResponse.success(HttpStatus.OK, "Expenses filtered by category successfully", expenses));
    }

    @GetMapping("/date-range")
    public ResponseEntity<ApiResponse<List<Expense>>> filterByDateRange(
            @RequestParam("startDate") String startDateStr,
            @RequestParam("endDate") String endDateStr) {

        LocalDateTime startDate = LocalDateTime.parse(startDateStr);
        LocalDateTime endDate = LocalDateTime.parse(endDateStr);
        List<Expense> expenses = expenseService.filterByDateRange(startDate, endDate);
        return ResponseEntity.ok(ApiResponse.success(HttpStatus.OK, "Expenses filtered by date range successfully", expenses));
    }

    @GetMapping("/search")
    public ResponseEntity<ApiResponse<List<Expense>>> searchExpenses(@RequestParam String keyword) {
        List<Expense> expenses = expenseService.searchExpenses(keyword);
        return ResponseEntity.ok(ApiResponse.success(HttpStatus.OK, "Expenses searched successfully", expenses));
    }
}