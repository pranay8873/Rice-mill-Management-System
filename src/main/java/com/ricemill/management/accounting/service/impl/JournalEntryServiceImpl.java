package com.ricemill.management.accounting.service.impl;

import com.ricemill.management.accounting.entity.*;
import com.ricemill.management.accounting.enums.AccountType;
import com.ricemill.management.accounting.enums.TransactionType;
import com.ricemill.management.accounting.repository.AccountRepository;
import com.ricemill.management.accounting.repository.JournalEntryLineRepository;
import com.ricemill.management.accounting.service.JournalEntryService;
import com.ricemill.management.accounting.repository.JournalEntryRepository;
import lombok.RequiredArgsConstructor;
import com.ricemill.management.common.exception.ResourceNotFoundException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

@Service
@RequiredArgsConstructor
public class JournalEntryServiceImpl implements JournalEntryService {

    private final JournalEntryRepository journalEntryRepository;
    private final JournalEntryLineRepository journalEntryLineRepository;
    private final AccountRepository accountRepository;

    @Override
    @Transactional
    public JournalEntry createEntry(String journalNumber, String description,
                                    TransactionType referenceType, Long referenceId) {
        JournalEntry entry = new JournalEntry();
        entry.setJournalNumber(journalNumber);
        entry.setDescription(description != null ? description.trim() : null);
        entry.setReferenceType(referenceType);
        entry.setReferenceId(referenceId);
        entry.setStatus(JournalEntry.Status.DRAFT);
        entry = journalEntryRepository.save(entry);
        return entry;
    }

    @Override
    @Transactional(readOnly = true)
    public JournalEntry getEntryById(Long id) {
        JournalEntry entry = journalEntryRepository.findById(id)
                .orElseThrow(() -> ResourceNotFoundException.of("JournalEntry", "id", id));
        // Force initialization of lines collection and their account proxies while session is open
        if (entry.getLines() != null) {
            for (JournalEntryLine line : entry.getLines()) {
                if (line.getAccount() != null) {
                    // Force initialization by accessing the account code
                    final String code = line.getAccount().getAccountCode();
                }
            }
        }
        entry.getLines().size();
        return entry;
    }

    @Override
    @Transactional
    public JournalEntry postEntry(Long id) {
        JournalEntry entry = getEntryById(id);
        if (entry.getStatus() == JournalEntry.Status.POSTED) {
            throw new IllegalArgumentException("Journal entry is already posted");
        }

        // Check if entry is balanced
        if (!entry.isBalanced()) {
            throw new IllegalArgumentException("Journal entry must have equal debits and credits before posting");
        }

        // Update account balances based on posted journal lines.
        // Assets and Expenses increase with debits, decrease with credits.
        // Liabilities, Equity and Income increase with credits, decrease with debits.
        if (entry.getLines() != null) {
            for (JournalEntryLine line : entry.getLines()) {
                Account account = line.getAccount();
                if (account == null) continue;
                // Reload within transaction to preserve optimistic locking
                Account managed = accountRepository.findById(account.getId())
                        .orElseThrow(() -> ResourceNotFoundException.of("Account", "id", account.getId()));
                BigDecimal current = managed.getCurrentBalance() != null ? managed.getCurrentBalance() : BigDecimal.ZERO;
                BigDecimal debit = line.getDebitAmount() != null ? line.getDebitAmount() : BigDecimal.ZERO;
                BigDecimal credit = line.getCreditAmount() != null ? line.getCreditAmount() : BigDecimal.ZERO;

                BigDecimal effect = BigDecimal.ZERO;
                boolean isDebitNormal = managed.getAccountType() == AccountType.ASSET
                        || managed.getAccountType() == AccountType.EXPENSE;
                if (debit.compareTo(BigDecimal.ZERO) > 0) {
                    effect = isDebitNormal ? debit : debit.negate();
                } else if (credit.compareTo(BigDecimal.ZERO) > 0) {
                    effect = isDebitNormal ? credit.negate() : credit;
                }
                managed.setCurrentBalance(current.add(effect));
                accountRepository.save(managed);
            }
        }

        entry.setStatus(JournalEntry.Status.POSTED);
        return journalEntryRepository.save(entry);
    }

    @Override
    @Transactional
    public JournalEntry reverseEntry(Long id) {
        JournalEntry entry = getEntryById(id);
        if (entry.getStatus() != JournalEntry.Status.POSTED) {
            throw new IllegalArgumentException("Only posted journal entries can be reversed");
        }

        // Check for duplicate reversal - look for existing reversal entries
        List<JournalEntry> existingEntries = journalEntryRepository.findByReferenceTypeAndReferenceId(
                entry.getReferenceType(), entry.getReferenceId());
        for (JournalEntry existing : existingEntries) {
            if (existing.getJournalNumber().startsWith("REV-") && !existing.getId().equals(id)) {
                throw new IllegalArgumentException("Journal entry has already been reversed");
            }
        }

        // Create a reversal entry
        JournalEntry reversal = new JournalEntry();
        reversal.setJournalNumber(generateReversalJournalNumber(entry.getJournalNumber()));
        reversal.setDescription("Reversal of: " + entry.getDescription());
        reversal.setReferenceType(entry.getReferenceType());
        reversal.setReferenceId(entry.getReferenceId());
        reversal.setStatus(JournalEntry.Status.DRAFT);

        // Save reversal first so lines can reference a managed entity
        reversal = journalEntryRepository.save(reversal);

        // Copy lines with debit/credit swapped
        for (JournalEntryLine line : entry.getLines()) {
            JournalEntryLine reversalLine = new JournalEntryLine();
            reversal.addLine(reversalLine);
            reversalLine.setAccount(line.getAccount());

            // Swap debit and credit
            BigDecimal originalDebit = line.getDebitAmount();
            BigDecimal originalCredit = line.getCreditAmount();

            if (originalDebit != null && originalDebit.compareTo(BigDecimal.ZERO) > 0) {
                reversalLine.setCreditAmount(originalDebit);
            } else if (originalCredit != null && originalCredit.compareTo(BigDecimal.ZERO) > 0) {
                reversalLine.setDebitAmount(originalCredit);
            } else {
                reversalLine.setDebitAmount(BigDecimal.ZERO);
                reversalLine.setCreditAmount(BigDecimal.ZERO);
            }
            journalEntryLineRepository.save(reversalLine);
        }

        return reversal;
    }

    @Override
    @Transactional(readOnly = true)
    public List<JournalEntry> getAllEntries() {
        List<JournalEntry> entries = journalEntryRepository.findAllByOrderByTransactionDateDesc();
        // Force initialization of lines collections and their account proxies
        for (JournalEntry entry : entries) {
            if (entry.getLines() != null) {
                for (JournalEntryLine line : entry.getLines()) {
                    if (line.getAccount() != null) {
                        // Force initialization by accessing the account code
                        final String code = line.getAccount().getAccountCode();
                    }
                }
            }
            entry.getLines().size();
        }
        return entries;
    }

    @Override
    @Transactional(readOnly = true)
    public List<JournalEntry> getPostedEntries() {
        List<JournalEntry> entries = journalEntryRepository.findByStatusOrderByTransactionDateDesc(JournalEntry.Status.POSTED);
        for (JournalEntry entry : entries) {
            if (entry.getLines() != null) {
                for (JournalEntryLine line : entry.getLines()) {
                    if (line.getAccount() != null) {
                        // Force initialization by accessing the account code
                        final String code = line.getAccount().getAccountCode();
                    }
                }
            }
            entry.getLines().size();
        }
        return entries;
    }

    @Override
    @Transactional(readOnly = true)
    public List<JournalEntry> getDraftEntries() {
        List<JournalEntry> entries = journalEntryRepository.findByStatusOrderByTransactionDateDesc(JournalEntry.Status.DRAFT);
        for (JournalEntry entry : entries) {
            if (entry.getLines() != null) {
                for (JournalEntryLine line : entry.getLines()) {
                    if (line.getAccount() != null) {
                        // Force initialization by accessing the account code
                        final String code = line.getAccount().getAccountCode();
                    }
                }
            }
            entry.getLines().size();
        }
        return entries;
    }

    @Override
    @Transactional(readOnly = true)
    public List<JournalEntry> searchEntries(String keyword) {
        List<JournalEntry> entries;
        if (keyword == null || keyword.isBlank()) {
            entries = getAllEntries();
        } else {
            entries = journalEntryRepository.findByDescriptionContaining(keyword);
        }
        for (JournalEntry entry : entries) {
            if (entry.getLines() != null) {
                for (JournalEntryLine line : entry.getLines()) {
                    if (line.getAccount() != null) {
                        // Force initialization by accessing the account code
                        final String code = line.getAccount().getAccountCode();
                    }
                }
            }
            entry.getLines().size();
        }
        return entries;
    }

    @Override
    @Transactional(readOnly = true)
    public Boolean isEntryBalanced(Long id) {
        JournalEntry entry = getEntryById(id);
        return entry.isBalanced();
    }

    @Override
    @Transactional(readOnly = true)
    public List<JournalEntryLine> getEntryLines(Long id) {
        JournalEntry entry = getEntryById(id);
        return entry.getLines();
    }

    private String generateReversalJournalNumber(String originalNumber) {
        // Generate reversal number based on original
        return "REV-" + originalNumber.replace("JE-", "");
    }
}