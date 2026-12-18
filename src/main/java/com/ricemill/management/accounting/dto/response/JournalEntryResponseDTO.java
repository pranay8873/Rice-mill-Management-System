package com.ricemill.management.accounting.dto.response;

import com.ricemill.management.accounting.entity.JournalEntry;
import com.ricemill.management.accounting.entity.JournalEntryLine;
import jakarta.persistence.Lob;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import com.ricemill.management.accounting.enums.TransactionType;
import lombok.Setter;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

/** DTO for JournalEntry API responses - avoids lazy loading issues. */
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class JournalEntryResponseDTO {

    private Long id;
    private String journalNumber;
    private LocalDateTime transactionDate;
    private String description;
    private String status;
    private TransactionType referenceType;
    private Long referenceId;
    private LocalDateTime createdAt;
    private List<JournalEntryLineResponseDTO> lines;
}