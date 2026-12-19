package com.ricemill.management.integration;

import com.ricemill.management.accounting.entity.Account;
import com.ricemill.management.accounting.entity.JournalEntry;
import com.ricemill.management.accounting.entity.JournalEntryLine;
import com.ricemill.management.accounting.enums.AccountType;
import com.ricemill.management.accounting.enums.TransactionType;
import com.ricemill.management.accounting.repository.AccountRepository;
import com.ricemill.management.accounting.repository.JournalEntryRepository;
import com.ricemill.management.accounting.service.JournalEntryService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest
@ActiveProfiles("test")
@Transactional
class AccountingReversalIntegrationTest {

    @Autowired
    private AccountRepository accountRepository;

    @Autowired
    private JournalEntryRepository journalEntryRepository;

    @Autowired
    private JournalEntryService journalEntryService;

    @Test
    void fullReversalWorkflow_restoresBalances() {
        // 1. Create accounts with known opening balances
        Account cash = new Account();
        cash.setAccountCode("CASH-RV");
        cash.setAccountName("Cash RV");
        cash.setAccountType(AccountType.ASSET);
        cash.setOpeningBalance(new BigDecimal("1000"));
        cash.setCurrentBalance(new BigDecimal("1000"));
        cash.setIsActive(true);
        cash = accountRepository.saveAndFlush(cash);

        Account income = new Account();
        income.setAccountCode("INC-RV");
        income.setAccountName("Income RV");
        income.setAccountType(AccountType.INCOME);
        income.setOpeningBalance(new BigDecimal("0"));
        income.setCurrentBalance(new BigDecimal("0"));
        income.setIsActive(true);
        income = accountRepository.saveAndFlush(income);

        BigDecimal cashBefore = cash.getCurrentBalance();
        BigDecimal incomeBefore = income.getCurrentBalance();

        // 2. Create balanced journal entry
        JournalEntry entry = new JournalEntry();
        entry.setJournalNumber("JE-RV-" + System.nanoTime());
        entry.setDescription("test reversal");
        entry.setReferenceType(TransactionType.INCOME);
        entry.setReferenceId(cash.getId());
        entry.setStatus(JournalEntry.Status.DRAFT);

        JournalEntryLine d = new JournalEntryLine();
        d.setAccount(cash);
        d.setDebitAmount(new BigDecimal("200"));
        d.setCreditAmount(BigDecimal.ZERO);

        JournalEntryLine c = new JournalEntryLine();
        c.setAccount(income);
        c.setDebitAmount(BigDecimal.ZERO);
        c.setCreditAmount(new BigDecimal("200"));

        entry.addLine(d);
        entry.addLine(c);
        entry = journalEntryRepository.saveAndFlush(entry);

        // 3. Post original
        JournalEntry posted = journalEntryService.postEntry(entry.getId());
        assertEquals(JournalEntry.Status.POSTED, posted.getStatus());

        // 4. Verify affected balances
        cash = accountRepository.findById(cash.getId()).orElseThrow();
        income = accountRepository.findById(income.getId()).orElseThrow();
        assertEquals(new BigDecimal("1200"), cash.getCurrentBalance());
        assertEquals(new BigDecimal("200"), income.getCurrentBalance());

        // 5. Reverse
        JournalEntry reversal = journalEntryService.reverseEntry(posted.getId());
        assertEquals(JournalEntry.Status.DRAFT, reversal.getStatus());
        JournalEntry revCheck = journalEntryRepository.findById(reversal.getId()).orElseThrow();
        assertEquals(2, revCheck.getLines().size());

        // 6. Balances unchanged while reversal is DRAFT
        cash = accountRepository.findById(cash.getId()).orElseThrow();
        income = accountRepository.findById(income.getId()).orElseThrow();
        assertEquals(new BigDecimal("1200"), cash.getCurrentBalance());
        assertEquals(new BigDecimal("200"), income.getCurrentBalance());

        // 7. Post reversal
        JournalEntry postedReversal = journalEntryService.postEntry(reversal.getId());
        assertEquals(JournalEntry.Status.POSTED, postedReversal.getStatus());

        // 8. Balances restored
        cash = accountRepository.findById(cash.getId()).orElseThrow();
        income = accountRepository.findById(income.getId()).orElseThrow();
        assertEquals(cashBefore, cash.getCurrentBalance());
        assertEquals(incomeBefore, income.getCurrentBalance());

        // 9. Second reversal rejected
        assertThrows(IllegalArgumentException.class, () -> journalEntryService.reverseEntry(posted.getId()));
    }
}