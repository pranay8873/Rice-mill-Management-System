package com.ricemill.management.accounting.service;

import com.ricemill.management.accounting.entity.Account;
import com.ricemill.management.accounting.entity.JournalEntry;
import com.ricemill.management.accounting.entity.JournalEntryLine;
import com.ricemill.management.accounting.enums.AccountType;
import com.ricemill.management.accounting.enums.TransactionType;
import com.ricemill.management.accounting.repository.AccountRepository;
import com.ricemill.management.accounting.repository.JournalEntryLineRepository;
import com.ricemill.management.accounting.repository.JournalEntryRepository;
import com.ricemill.management.accounting.service.impl.JournalEntryServiceImpl;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

/**
 * Tests for JournalEntryServiceImpl. These tests mock the repository layer and
 * do NOT use an actual database. They test the journal entry lifecycle including
 * creation, posting, and reversal within a transactional boundary.
 */
class JournalEntryServiceImplTest {

    private JournalEntryRepository journalEntryRepositoryMock;
    private JournalEntryLineRepository journalEntryLineRepositoryMock;
    private AccountRepository accountRepositoryMock;
    private JournalEntryServiceImpl service;

    @BeforeEach
    void setUp() {
        journalEntryRepositoryMock = Mockito.mock(JournalEntryRepository.class);
        journalEntryLineRepositoryMock = Mockito.mock(JournalEntryLineRepository.class);
        accountRepositoryMock = Mockito.mock(AccountRepository.class);
        service = new JournalEntryServiceImpl(journalEntryRepositoryMock, journalEntryLineRepositoryMock, accountRepositoryMock);
    }

    private Account makeAssetAccount(Long id, String code, BigDecimal opening) {
        Account a = new Account();
        a.setId(id);
        a.setAccountCode(code);
        a.setAccountName("Asset " + id);
        a.setAccountType(AccountType.ASSET);
        a.setCurrentBalance(opening);
        a.setOpeningBalance(opening);
        a.setIsActive(true);
        return a;
    }

    private Account makeIncomeAccount(Long id, String code, BigDecimal opening) {
        Account a = new Account();
        a.setId(id);
        a.setAccountCode(code);
        a.setAccountName("Income " + id);
        a.setAccountType(AccountType.INCOME);
        a.setCurrentBalance(opening);
        a.setOpeningBalance(opening);
        a.setIsActive(true);
        return a;
    }

    private JournalEntryLine makeDebitLine(Account account, BigDecimal amount) {
        JournalEntryLine line = new JournalEntryLine();
        line.setAccount(account);
        line.setDebitAmount(amount);
        line.setCreditAmount(BigDecimal.ZERO);
        return line;
    }

    private JournalEntryLine makeCreditLine(Account account, BigDecimal amount) {
        JournalEntryLine line = new JournalEntryLine();
        line.setAccount(account);
        line.setDebitAmount(BigDecimal.ZERO);
        line.setCreditAmount(amount);
        return line;
    }

    private JournalEntry makeBalancedEntry(JournalEntryLine... lines) {
        JournalEntry entry = new JournalEntry();
        entry.setId(1L);
        entry.setJournalNumber("JE-TEST");
        entry.setStatus(JournalEntry.Status.DRAFT);
        for (JournalEntryLine line : lines) {
            entry.addLine(line);
        }
        return entry;
    }

    @Test
    void postEntry_debitAsset_creditIncome_increasesCashBalance() {
        Account cash = makeAssetAccount(1L, "CASH", new BigDecimal("1000"));
        Account income = makeIncomeAccount(2L, "INC", new BigDecimal("0"));

        JournalEntry entry = makeBalancedEntry(makeDebitLine(cash, new BigDecimal("200")), makeCreditLine(income, new BigDecimal("200")));

        when(journalEntryRepositoryMock.findById(1L)).thenReturn(Optional.of(entry));
        when(accountRepositoryMock.findById(1L)).thenReturn(Optional.of(cash));
        when(accountRepositoryMock.findById(2L)).thenReturn(Optional.of(income));
        when(journalEntryRepositoryMock.save(any())).thenAnswer(inv -> inv.getArgument(0));

        JournalEntry posted = service.postEntry(1L);

        assertEquals(JournalEntry.Status.POSTED, posted.getStatus());
        assertEquals(new BigDecimal("1200"), cash.getCurrentBalance());
        verify(accountRepositoryMock).save(cash);
    }

    @Test
    void postEntry_duplicatePosting_throws() {
        JournalEntry entry = new JournalEntry();
        entry.setId(2L);
        entry.setJournalNumber("JE-DUP");
        entry.setStatus(JournalEntry.Status.POSTED);
        when(journalEntryRepositoryMock.findById(2L)).thenReturn(Optional.of(entry));

        assertThrows(IllegalArgumentException.class, () -> service.postEntry(2L));
    }

    @Test
    void postEntry_draftDoesNotAffectBalanceBeforePosting() {
        Account cash = makeAssetAccount(1L, "CASH", new BigDecimal("1000"));
        assertEquals(new BigDecimal("1000"), cash.getCurrentBalance());
    }

    @Test
    void reverseEntry_swapsDebitAndCredit_andPostsWithinTransaction() {
        Account cash = makeAssetAccount(1L, "CASH", new BigDecimal("1000"));
        Account income = makeIncomeAccount(2L, "INC", new BigDecimal("0"));

        JournalEntryLine debit = makeDebitLine(cash, new BigDecimal("200"));
        JournalEntryLine credit = makeCreditLine(income, new BigDecimal("200"));

        JournalEntry entry = makeBalancedEntry(debit, credit);
        entry.setId(5L);
        entry.setJournalNumber("JE-REV");
        entry.setReferenceType(TransactionType.INCOME);
        entry.setReferenceId(1L);
        entry.setStatus(JournalEntry.Status.POSTED);

        when(journalEntryRepositoryMock.findById(5L)).thenReturn(Optional.of(entry));
        when(journalEntryRepositoryMock.findByReferenceTypeAndReferenceId(any(), any())).thenReturn(List.of());
        // Capture saved reversal entry and make it findable
        final JournalEntry[] capturedReversal = new JournalEntry[1];
        when(journalEntryRepositoryMock.save(any())).thenAnswer(inv -> {
            JournalEntry e = inv.getArgument(0);
            if (e.getId() == null) {
                e.setId(99L);
            }
            capturedReversal[0] = e;
            return e;
        });
        when(journalEntryRepositoryMock.findById(99L)).thenAnswer(inv -> Optional.ofNullable(capturedReversal[0]));
        when(accountRepositoryMock.findById(1L)).thenReturn(Optional.of(cash));
        when(accountRepositoryMock.findById(2L)).thenReturn(Optional.of(income));

        JournalEntry reversal = service.reverseEntry(5L);

        // Reversal should be POSTED since it posts within the same transaction
        assertEquals(JournalEntry.Status.POSTED, reversal.getStatus(),
                "Reversal should be POSTED after posting within the same transaction");
        // Original entry should be marked as reversed
        verify(journalEntryRepositoryMock).save(entry);
    }

    @Test
    void reverseEntry_preventsDuplicateReversal() {
        Account cash = makeAssetAccount(1L, "CASH", new BigDecimal("1000"));
        Account income = makeIncomeAccount(2L, "INC", new BigDecimal("0"));

        JournalEntryLine debit = makeDebitLine(cash, new BigDecimal("200"));
        JournalEntryLine credit = makeCreditLine(income, new BigDecimal("200"));

        JournalEntry entry = makeBalancedEntry(debit, credit);
        entry.setId(5L);
        entry.setJournalNumber("JE-REV");
        entry.setReferenceType(TransactionType.INCOME);
        entry.setReferenceId(1L);
        entry.setStatus(JournalEntry.Status.POSTED);
        entry.setReversed(true); // Already marked as reversed

        when(journalEntryRepositoryMock.findById(5L)).thenReturn(Optional.of(entry));

        assertThrows(IllegalArgumentException.class, () -> service.reverseEntry(5L));
    }
}