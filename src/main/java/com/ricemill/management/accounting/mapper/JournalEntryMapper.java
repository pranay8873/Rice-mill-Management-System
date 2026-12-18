package com.ricemill.management.accounting.mapper;

import com.ricemill.management.accounting.dto.response.JournalEntryLineResponseDTO;
import com.ricemill.management.accounting.dto.response.JournalEntryResponseDTO;
import com.ricemill.management.accounting.entity.JournalEntry;
import com.ricemill.management.accounting.entity.JournalEntryLine;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.stream.Collectors;

@Component
public class JournalEntryMapper {

    public JournalEntryResponseDTO toResponse(JournalEntry entry) {
        JournalEntryResponseDTO dto = new JournalEntryResponseDTO();
        dto.setId(entry.getId());
        dto.setJournalNumber(entry.getJournalNumber());
        dto.setTransactionDate(entry.getTransactionDate());
        dto.setDescription(entry.getDescription());
        dto.setStatus(entry.getStatus() != null ? entry.getStatus().name() : null);
        dto.setReferenceType(entry.getReferenceType());
        dto.setReferenceId(entry.getReferenceId());
        dto.setCreatedAt(entry.getCreatedAt());

        if (entry.getLines() != null && !entry.getLines().isEmpty()) {
            dto.setLines(entry.getLines().stream()
                    .map(this::toLineResponse)
                    .collect(Collectors.toList()));
        }

        return dto;
    }

    public JournalEntryLineResponseDTO toLineResponse(JournalEntryLine line) {
        JournalEntryLineResponseDTO dto = new JournalEntryLineResponseDTO();
        dto.setId(line.getId());
        dto.setJournalEntryId(line.getJournalEntry() != null ? line.getJournalEntry().getId() : null);
        if (line.getAccount() != null) {
            dto.setAccountId(line.getAccount().getId());
            dto.setAccountCode(line.getAccount().getAccountCode());
            dto.setAccountName(line.getAccount().getAccountName());
        }
        dto.setDebitAmount(line.getDebitAmount());
        dto.setCreditAmount(line.getCreditAmount());
        return dto;
    }

    public List<JournalEntryResponseDTO> toResponseList(List<JournalEntry> entries) {
        return entries.stream()
                .map(this::toResponse)
                .collect(Collectors.toList());
    }
}