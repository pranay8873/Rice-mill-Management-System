package com.ricemill.management.integration;

import com.ricemill.management.accounting.entity.Account;
import com.ricemill.management.accounting.entity.JournalEntry;
import com.ricemill.management.accounting.entity.JournalEntryLine;
import com.ricemill.management.accounting.enums.AccountType;
import com.ricemill.management.accounting.enums.TransactionType;
import com.ricemill.management.accounting.repository.AccountRepository;
import com.ricemill.management.accounting.repository.JournalEntryRepository;
import com.ricemill.management.accounting.service.JournalEntryService;
import com.ricemill.management.common.exception.ResourceNotFoundException;
import jakarta.persistence.EntityNotFoundException;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import jakarta.persistence.EntityManager;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest
@ActiveProfiles("test")
@Transactional
class AccountingRollbackIntegrationTest {

    @Autowired
    private AccountRepository accountRepository;

    @Autowired
    private JournalEntryRepository journalEntryRepository;

    @Autowired
    private JournalEntryService journalEntryService;

    @Autowired
    private EntityManager entityManager;

    @Test
    void postingFailure_rollsBackStatusAndBalances() {
        Account cash = new Account();
        cash.setAccountCode("CASH-RB");
        cash.setAccountName("Cash RB");
        cash.setAccountType(AccountType.ASSET);
        cash.setOpeningBalance(new BigDecimal("1000"));
        cash.setCurrentBalance(new BigDecimal("1000"));
        cash.setIsActive(true);
        cash = accountRepository.saveAndFlush(cash);

        Account other = new Account();
        other.setAccountCode("OTHER-RB");
        other.setAccountName("Other RB");
        other.setAccountType(AccountType.INCOME);
        other.setOpeningBalance(new BigDecimal("0"));
        other.setCurrentBalance(new BigDecimal("0"));
        other.setIsActive(true);
        other = accountRepository.saveAndFlush(other);

        // Create entry referencing both accounts
        JournalEntry entry = new JournalEntry();
        entry.setJournalNumber("JE-RB-" + System.nanoTime());
        entry.setDescription("rollback test");
        entry.setReferenceType(TransactionType.INCOME);
        entry.setReferenceId(cash.getId());
        entry.setStatus(JournalEntry.Status.DRAFT);

        JournalEntryLine d = new JournalEntryLine();
        d.setAccount(cash);
        d.setDebitAmount(new BigDecimal("200"));
        d.setCreditAmount(BigDecimal.ZERO);
        entry.addLine(d);

        JournalEntryLine c = new JournalEntryLine();
        c.setAccount(other);
        c.setDebitAmount(BigDecimal.ZERO);
        c.setCreditAmount(new BigDecimal("200"));
        entry.addLine(c);

        entry = journalEntryRepository.saveAndFlush(entry);
        final Long entryId = entry.getId();
        final Long cashId = cash.getId();

        // Point the second line at a non-existent account id to force failure during posting
        entityManager.createNativeQuery("SET REFERENTIAL_INTEGRITY FALSE").executeUpdate();
        entityManager.createNativeQuery("UPDATE journal_entry_lines SET account_id = ? WHERE journal_entry_id = ? AND account_id = ?")
                .setParameter(1, 999999L)
                .setParameter(2, entryId)
                .setParameter(3, other.getId())
                .executeUpdate();
        entityManager.createNativeQuery("SET REFERENTIAL_INTEGRITY TRUE").executeUpdate();
        entityManager.clear();

        // posting should throw (account not found)
        assertThrows(EntityNotFoundException.class, () -> journalEntryService.postEntry(entryId));

        // entry should remain DRAFT
        JournalEntry after = journalEntryRepository.findById(entryId).orElseThrow();
        assertEquals(JournalEntry.Status.DRAFT, after.getStatus());

        // cash balance unchanged
        Account cashAfter = accountRepository.findById(cashId).orElseThrow();
        assertEquals(0, new BigDecimal("1000").compareTo(cashAfter.getCurrentBalance()));
    }
}