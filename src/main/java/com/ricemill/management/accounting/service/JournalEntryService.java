package com.ricemill.management.accounting.service;

import com.ricemill.management.accounting.entity.JournalEntry;
import com.ricemill.management.accounting.entity.JournalEntryLine;
import com.ricemill.management.accounting.enums.TransactionType;
import java.math.BigDecimal;
import java.util.List;

public interface JournalEntryService {

    JournalEntry createEntry(String journalNumber, String description,
                            TransactionType referenceType, Long referenceId);

    JournalEntry getEntryById(Long id);

    JournalEntry postEntry(Long id);

    JournalEntry reverseEntry(Long id);

    List<JournalEntry> getAllEntries();

    List<JournalEntry> getPostedEntries();

    List<JournalEntry> getDraftEntries();

    List<JournalEntry> searchEntries(String keyword);

    Boolean isEntryBalanced(Long id);

    List<JournalEntryLine> getEntryLines(Long id);
}