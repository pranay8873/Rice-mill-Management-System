package com.ricemill.management.accounting.controller;

import com.ricemill.management.accounting.entity.Account;
import com.ricemill.management.accounting.enums.AccountType;
import com.ricemill.management.accounting.service.AccountService;
import com.ricemill.management.common.response.ApiResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.math.BigDecimal;
import java.util.List;

@RestController
@RequestMapping("/api/v1/accounting/accounts")
@RequiredArgsConstructor
@PreAuthorize("hasAnyRole('ADMIN', 'ACCOUNTANT', 'MANAGER')")
public class AccountController {

    private final AccountService accountService;

    @PostMapping
    @PreAuthorize("hasAnyRole('ADMIN', 'ACCOUNTANT')")
    public ResponseEntity<ApiResponse<Account>> createAccount(
            @RequestParam String accountCode,
            @RequestParam String accountName,
            @RequestParam AccountType accountType,
            @RequestParam(required = false) String description,
            @RequestParam(required = false) BigDecimal openingBalance) {

        Account account = accountService.createAccount(accountCode, accountName, accountType, description, openingBalance);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.success(HttpStatus.CREATED, "Account created successfully", account));
    }

    @GetMapping
    public ResponseEntity<ApiResponse<List<Account>>> getAllAccounts() {
        List<Account> accounts = accountService.getAllAccounts();
        return ResponseEntity.ok(ApiResponse.success(HttpStatus.OK, "Accounts retrieved successfully", accounts));
    }

    @GetMapping("/{id}")
    public ResponseEntity<ApiResponse<Account>> getAccountById(@PathVariable Long id) {
        Account account = accountService.getAccountById(id);
        return ResponseEntity.ok(ApiResponse.success(HttpStatus.OK, "Account retrieved successfully", account));
    }

    @PutMapping("/{id}")
    @PreAuthorize("hasAnyRole('ADMIN', 'ACCOUNTANT')")
    public ResponseEntity<ApiResponse<Account>> updateAccount(
            @PathVariable Long id,
            @RequestParam(required = false) String accountName,
            @RequestParam(required = false) AccountType accountType,
            @RequestParam(required = false) String description,
            @RequestParam(required = false) BigDecimal currentBalance) {

        Account account = accountService.updateAccount(id, accountName, accountType, description, currentBalance);
        return ResponseEntity.ok(ApiResponse.success(HttpStatus.OK, "Account updated successfully", account));
    }

    @PatchMapping("/{id}/deactivate")
    @PreAuthorize("hasAnyRole('ADMIN', 'ACCOUNTANT')")
    public ResponseEntity<ApiResponse<Void>> deactivateAccount(@PathVariable Long id) {
        accountService.deactivateAccount(id);
        return ResponseEntity.ok(ApiResponse.success(HttpStatus.OK, "Account deactivated successfully", null));
    }

    @GetMapping("/{id}/balance")
    public ResponseEntity<ApiResponse<Object>> getAccountBalance(@PathVariable Long id) {
        Account account = accountService.getAccountById(id);
        return ResponseEntity.ok(ApiResponse.success(HttpStatus.OK,
                "Account balance retrieved",
                new Object[]{
                        account.getId(),
                        account.getAccountCode(),
                        account.getAccountName(),
                        account.getCurrentBalance()
                }));
    }

    @GetMapping("/type/{type}")
    public ResponseEntity<ApiResponse<List<Account>>> getAccountsByType(@PathVariable AccountType type) {
        List<Account> accounts = accountService.getAccountsByType(type);
        return ResponseEntity.ok(ApiResponse.success(HttpStatus.OK, "Accounts retrieved successfully", accounts));
    }

    @GetMapping("/search")
    public ResponseEntity<ApiResponse<List<Account>>> searchAccounts(@RequestParam String keyword) {
        List<Account> accounts = accountService.searchAccounts(keyword);
        return ResponseEntity.ok(ApiResponse.success(HttpStatus.OK, "Accounts searched successfully", accounts));
    }
}