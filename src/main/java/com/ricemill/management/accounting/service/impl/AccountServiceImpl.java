package com.ricemill.management.accounting.service.impl;

import com.ricemill.management.accounting.entity.Account;
import com.ricemill.management.accounting.enums.AccountType;
import com.ricemill.management.accounting.repository.AccountRepository;
import com.ricemill.management.accounting.service.AccountService;
import com.ricemill.management.common.exception.ResourceNotFoundException;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

@Service
@RequiredArgsConstructor
public class AccountServiceImpl implements AccountService {

    private final AccountRepository accountRepository;

    @Override
    @Transactional
    public Account createAccount(String accountCode, String accountName, AccountType accountType,
                                 String description, BigDecimal openingBalance) {
        Account account = new Account();
        account.setAccountCode(accountCode != null ? accountCode.trim() : null);
        account.setAccountName(accountName != null ? accountName.trim() : null);
        account.setAccountType(accountType);
        account.setDescription(description != null ? description.trim() : null);
        account.setOpeningBalance(openingBalance);
        account.setCurrentBalance(openingBalance != null ? openingBalance : BigDecimal.ZERO);
        account.setIsActive(true);
        account = accountRepository.save(account);
        return account;
    }

    @Override
    @Transactional(readOnly = true)
    public List<Account> getAllAccounts() {
        return accountRepository.findByIsActiveTrueOrderByAccountCodeAsc();
    }

    @Override
    @Transactional(readOnly = true)
    public Account getAccountById(Long id) {
        return accountRepository.findById(id)
                .orElseThrow(() -> ResourceNotFoundException.of("Account", "id", id));
    }

    @Override
    @Transactional
    public Account updateAccount(Long id, String accountName, AccountType accountType,
                                 String description, BigDecimal currentBalance) {
        Account account = getAccountById(id);
        account.setAccountName(accountName != null ? accountName.trim() : null);
        account.setAccountType(accountType);
        account.setDescription(description != null ? description.trim() : null);
        account.setCurrentBalance(currentBalance);
        return accountRepository.save(account);
    }

    @Override
    @Transactional
    public void deactivateAccount(Long id) {
        Account account = getAccountById(id);
        account.setIsActive(false);
        accountRepository.save(account);
    }

    @Override
    @Transactional(readOnly = true)
    public List<Account> searchAccounts(String keyword) {
        if (keyword == null || keyword.isBlank()) {
            return getAllAccounts();
        }
        return accountRepository.findByAccountCodeContainingOrAccountNameContaining(
                keyword, keyword);
    }

    @Override
    @Transactional(readOnly = true)
    public List<Account> getAccountsByType(AccountType accountType) {
        return accountRepository.findByAccountType(accountType);
    }
}