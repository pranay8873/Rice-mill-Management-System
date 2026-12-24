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
        // Validate that journalNumber is not null/empty
        if (journalNumber == null || journalNumber.trim().isEmpty()) {
            throw new IllegalArgumentException("Journal number must not be empty");
        }
        JournalEntry entry = new JournalEntry();
        entry.setJournalNumber(journalNumber.trim());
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

        // Validate entry is not empty
        if (entry.getLines() == null || entry.getLines().isEmpty()) {
            throw new IllegalArgumentException("Journal entry must have at least one line");
        }

        // Validate each line
        for (JournalEntryLine line : entry.getLines()) {
            // Account must be valid
            if (line.getAccount() == null) {
                throw new IllegalArgumentException("Every journal line must reference a valid account");
            }
            Account account = accountRepository.findById(line.getAccount().getId())
                    .orElseThrow(() -> ResourceNotFoundException.of("Account", "id", line.getAccount().getId()));
            if (!Boolean.TRUE.equals(account.getIsActive())) {
                throw new IllegalArgumentException("Account must be active: " + account.getAccountCode());
            }

            // Amounts must be non-negative
            BigDecimal debit = line.getDebitAmount() != null ? line.getDebitAmount() : BigDecimal.ZERO;
            BigDecimal credit = line.getCreditAmount() != null ? line.getCreditAmount() : BigDecimal.ZERO;
            if (debit.compareTo(BigDecimal.ZERO) < 0) {
                throw new IllegalArgumentException("Debit amount must be non-negative");
            }
            if (credit.compareTo(BigDecimal.ZERO) < 0) {
                throw new IllegalArgumentException("Credit amount must be non-negative");
            }

            // Exactly one positive side per line
            if (debit.compareTo(BigDecimal.ZERO) > 0 && credit.compareTo(BigDecimal.ZERO) > 0) {
                throw new IllegalArgumentException("A journal line cannot have both debit and credit amounts");
            }
            if (debit.compareTo(BigDecimal.ZERO) == 0 && credit.compareTo(BigDecimal.ZERO) == 0) {
                throw new IllegalArgumentException("A journal line must have either a debit or credit amount");
            }
        }

        // Check if entry is balanced
        if (!entry.isBalanced()) {
            throw new IllegalArgumentException("Journal entry must have equal debits and credits before posting");
        }

        // Update account balances based on posted journal lines.
        // Assets and Expenses increase with debits, decrease with credits.
        // Liabilities, Equity and Income increase with credits, decrease with debits.
        for (JournalEntryLine line : entry.getLines()) {
            Account account = line.getAccount();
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

        // Prevent duplicate reversal using the reversed flag on the original entry
        if (Boolean.TRUE.equals(entry.getReversed())) {
            throw new IllegalArgumentException("This journal entry has already been reversed");
        }

        // Prevent reversing a reversal entry (entries with journalNumber starting with REV-)
        if (entry.getJournalNumber() != null && entry.getJournalNumber().startsWith("REV-")) {
            throw new IllegalArgumentException("Cannot reverse a reversal entry; use the original entry instead");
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
            BigDecimal originalDebit = line.getDebitAmount() != null ? line.getDebitAmount() : BigDecimal.ZERO;
            BigDecimal originalCredit = line.getCreditAmount() != null ? line.getCreditAmount() : BigDecimal.ZERO;

            if (originalDebit.compareTo(BigDecimal.ZERO) > 0) {
                reversalLine.setCreditAmount(originalDebit);
                reversalLine.setDebitAmount(BigDecimal.ZERO);
            } else if (originalCredit.compareTo(BigDecimal.ZERO) > 0) {
                reversalLine.setDebitAmount(originalCredit);
                reversalLine.setCreditAmount(BigDecimal.ZERO);
            } else {
                reversalLine.setDebitAmount(BigDecimal.ZERO);
                reversalLine.setCreditAmount(BigDecimal.ZERO);
            }
            journalEntryLineRepository.save(reversalLine);
        }

        // Now post the reversal within the same transaction
        try {
            postEntry(reversal.getId());
            // Only mark original as reversed after successful posting
            entry.setReversed(true);
            journalEntryRepository.save(entry);
        } catch (Exception e) {
            // If posting fails, roll back - the reversal remains DRAFT, original not marked
            // Delete the reversal lines and entry to clean up
            for (JournalEntryLine line : reversal.getLines()) {
                journalEntryLineRepository.delete(line);
            }
            journalEntryRepository.delete(reversal);
            throw new IllegalArgumentException("Reversal posting failed: " + e.getMessage());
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