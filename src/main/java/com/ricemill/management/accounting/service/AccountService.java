package com.ricemill.management.accounting.service;

import com.ricemill.management.accounting.entity.Account;
import com.ricemill.management.accounting.enums.AccountType;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

public interface AccountService {

    Account createAccount(String accountCode, String accountName, AccountType accountType,
                          String description, BigDecimal openingBalance);

    List<Account> getAllAccounts();

    Account getAccountById(Long id);

    Account updateAccount(Long id, String accountName, AccountType accountType,
                          String description, BigDecimal currentBalance);

    void deactivateAccount(Long id);

    List<Account> searchAccounts(String keyword);

    List<Account> getAccountsByType(AccountType accountType);
}