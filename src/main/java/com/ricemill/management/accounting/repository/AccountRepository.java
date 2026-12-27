package com.ricemill.management.accounting.repository;

import com.ricemill.management.accounting.entity.Account;
import com.ricemill.management.accounting.enums.AccountType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;
import java.util.List;
import java.util.Optional;

@Repository
public interface AccountRepository extends JpaRepository<Account, Long> {

    List<Account> findByAccountType(AccountType accountType);

    Optional<Account> findByIdAndIsActiveTrue(Long id);

    Optional<Account> findByAccountCode(String accountCode);

    /**
     * Counts accounts whose code matches the given value after trimming whitespace.
     * Used by CoreAccountSeeder to detect accounts that exist under a code with
     * leading/trailing spaces so we never insert a duplicate with a differently
     * formatted code.
     */
    @Query("SELECT COUNT(a) FROM Account a WHERE TRIM(a.accountCode) = TRIM(:code)")
    long countByAccountCodeTrimmed(@Param("code") String accountCode);

    List<Account> findByAccountCodeContainingOrAccountNameContaining(String code, String name);

    List<Account> findByIsActiveTrueOrderByAccountCodeAsc();
}