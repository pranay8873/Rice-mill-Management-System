package com.ricemill.management.accounting.dto.response;

import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import java.math.BigDecimal;

/** DTO for JournalEntryLine API responses - avoids lazy loading issues. */
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class JournalEntryLineResponseDTO {

    private Long id;
    private Long journalEntryId;
    private Long accountId;
    private String accountCode;
    private String accountName;
    private BigDecimal debitAmount;
    private BigDecimal creditAmount;
}