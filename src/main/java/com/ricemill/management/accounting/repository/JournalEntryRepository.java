package com.ricemill.management.accounting.repository;

import com.ricemill.management.accounting.entity.JournalEntry;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

@Repository
public interface JournalEntryRepository extends JpaRepository<JournalEntry, Long> {

    List<JournalEntry> findByStatusOrderByTransactionDateDesc(JournalEntry.Status status);

    List<JournalEntry> findByStatusAndTransactionDateBetween(JournalEntry.Status status, LocalDate startDate, LocalDate endDate);

    List<JournalEntry> findByStatusAndTransactionDateBetween(JournalEntry.Status status, LocalDateTime startDateTime, LocalDateTime endDateTime);

    List<JournalEntry> findByStatusAndTransactionDateBefore(JournalEntry.Status status, LocalDate date);

    List<JournalEntry> findByStatusAndTransactionDateBefore(JournalEntry.Status status, LocalDateTime dateTime);

    List<JournalEntry> findByReferenceTypeAndReferenceId(com.ricemill.management.accounting.enums.TransactionType referenceType, Long referenceId);

    List<JournalEntry> findByTransactionDateBetweenOrderByTransactionDateDesc(
            LocalDateTime startDate, LocalDateTime endDate);

    List<JournalEntry> findAllByOrderByTransactionDateDesc();

    List<JournalEntry> findByDescriptionContaining(String keyword);
}