package com.ricemill.management.accounting.config;

import com.ricemill.management.accounting.entity.Account;
import com.ricemill.management.accounting.enums.AccountType;
import com.ricemill.management.accounting.repository.AccountRepository;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.CommandLineRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.math.BigDecimal;
import java.util.List;

/**
 * Ensures the core Chart of Accounts rows required by procurement, sales, and
 * accounting reconciliation exist on startup.
 *
 * <p>Strictly idempotent: existing accounts are never modified, reactivated,
 * overwritten, or deleted, so existing balances and journal entries are always
 * preserved.</p>
 */
@Slf4j
@Configuration
@ConditionalOnProperty(
        name = "app.accounting.seed-core-accounts",
        havingValue = "true",
        matchIfMissing = true
)
public class CoreAccountSeeder {

    public record CoreAccountSeed(String code, String name, AccountType type, String description) {}

    public static final List<CoreAccountSeed> CORE_ACCOUNTS = List.of(
            new CoreAccountSeed("INV-001", "Inventory", AccountType.ASSET,
                    "Paddy and finished goods inventory control account"),
            new CoreAccountSeed("AP-001", "Accounts Payable", AccountType.LIABILITY,
                    "Farmer payables control account for paddy procurement"),
            new CoreAccountSeed("CASH-001", "Cash on Hand", AccountType.ASSET,
                    "Primary cash account for procurement payments and sales receipts"),
            new CoreAccountSeed("AR-001", "Accounts Receivable", AccountType.ASSET,
                    "Customer receivables control account for confirmed sales"),
            new CoreAccountSeed("REV-001", "Sales Revenue", AccountType.INCOME,
                    "Revenue account credited on sales order confirmation"),
            new CoreAccountSeed("ADV-001", "Customer Advances", AccountType.LIABILITY,
                    "Customer prepayment liability for draft sales orders")
    );

    @Bean
    public CommandLineRunner seedCoreAccounts(AccountRepository accountRepository) {
        return args -> {
            int created = seedMissingCoreAccounts(accountRepository);
            if (created > 0) {
                log.info("Seeded {} missing core accounting account(s).", created);
            }
        };
    }

    /**
     * Inserts only missing core accounts by {@code accountCode}. Never updates or deletes
     * any existing account row.
     */
    public static int seedMissingCoreAccounts(AccountRepository accountRepository) {
        int created = 0;
        for (CoreAccountSeed seed : CORE_ACCOUNTS) {
            // Use a trimmed comparison so an account stored with leading/trailing
            // whitespace in its code (e.g. " CASH-001") is still recognised and
            // never duplicated by a differently-formatted code.
            if (accountRepository.countByAccountCodeTrimmed(seed.code()) == 0) {
                Account account = new Account();
                account.setAccountCode(seed.code().trim());
                account.setAccountName(seed.name());
                account.setAccountType(seed.type());
                account.setDescription(seed.description());
                account.setOpeningBalance(BigDecimal.ZERO);
                account.setCurrentBalance(BigDecimal.ZERO);
                account.setIsActive(true);
                accountRepository.save(account);
                created++;
            }
        }
        return created;
    }
}
