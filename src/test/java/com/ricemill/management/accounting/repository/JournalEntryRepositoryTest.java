package com.ricemill.management.accounting.repository;

import com.ricemill.management.accounting.entity.JournalEntry;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.jdbc.AutoConfigureTestDatabase;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.test.context.ActiveProfiles;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;

@DataJpaTest
@ActiveProfiles("test")
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
class JournalEntryRepositoryTest {

    @Autowired
    private JournalEntryRepository journalEntryRepository;

    @Autowired
    private EntityManager entityManager;

    private JournalEntry saveEntry(JournalEntry.Status status, LocalDateTime transactionDate) {
        JournalEntry e = new JournalEntry();
        e.setJournalNumber("JE-" + UUID.randomUUID().toString().substring(0, 8));
        e.setDescription("test");
        e.setStatus(status);
        JournalEntry saved = journalEntryRepository.saveAndFlush(e);
        // Override transaction_date (PrePersist sets it to now)
        entityManager.createNativeQuery("UPDATE journal_entries SET transaction_date = ? WHERE id = ?")
                .setParameter(1, java.sql.Timestamp.valueOf(transactionDate))
                .setParameter(2, saved.getId())
                .executeUpdate();
        entityManager.flush();
        entityManager.clear();
        return journalEntryRepository.findById(saved.getId()).orElseThrow();
    }

    @Test
    void betweenQuery_respectsStartAndEndOfDayBoundaries() {
        LocalDateTime boundary = LocalDateTime.of(2026, 1, 15, 0, 0, 0);
        LocalDateTime endOfDay = LocalDateTime.of(2026, 1, 15, 23, 59, 59);
        LocalDateTime before = LocalDateTime.of(2026, 1, 14, 23, 59, 59);
        LocalDateTime after = LocalDateTime.of(2026, 1, 16, 0, 0, 0);
        LocalDateTime onBoundary = LocalDateTime.of(2026, 1, 15, 12, 0, 0);

        saveEntry(JournalEntry.Status.POSTED, boundary);
        saveEntry(JournalEntry.Status.POSTED, endOfDay);
        saveEntry(JournalEntry.Status.POSTED, onBoundary);
        saveEntry(JournalEntry.Status.POSTED, before);
        saveEntry(JournalEntry.Status.POSTED, after);
        saveEntry(JournalEntry.Status.DRAFT, onBoundary); // should be excluded

        List<JournalEntry> result = journalEntryRepository.findByStatusAndTransactionDateBetween(
                JournalEntry.Status.POSTED,
                boundary,
                endOfDay);

        assertEquals(3, result.size());
    }

    @Test
    void betweenQuery_emptyRange_returnsEmpty() {
        List<JournalEntry> result = journalEntryRepository.findByStatusAndTransactionDateBetween(
                JournalEntry.Status.POSTED,
                LocalDateTime.of(2025, 1, 1, 0, 0, 0),
                LocalDateTime.of(2025, 1, 1, 23, 59, 59));
        assertEquals(0, result.size());
    }
}