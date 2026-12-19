package com.ricemill.management.accounting.controller;

import com.ricemill.management.accounting.dto.response.JournalEntryResponseDTO;
import com.ricemill.management.accounting.entity.JournalEntry;
import com.ricemill.management.accounting.enums.TransactionType;
import com.ricemill.management.accounting.mapper.JournalEntryMapper;
import com.ricemill.management.accounting.service.JournalEntryService;
import com.ricemill.management.common.response.ApiResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import com.ricemill.management.accounting.dto.response.JournalEntryLineResponseDTO;
import com.ricemill.management.accounting.entity.JournalEntryLine;
import java.util.List;
import java.util.stream.Collectors;

@RestController
@RequestMapping("/api/v1/accounting/journal-entries")
@RequiredArgsConstructor
@PreAuthorize("hasAnyRole('ADMIN', 'ACCOUNTANT', 'MANAGER')")
public class JournalEntryController {

    private final JournalEntryService journalEntryService;
    private final JournalEntryMapper journalEntryMapper;

    @PostMapping
    @PreAuthorize("hasAnyRole('ADMIN', 'ACCOUNTANT')")
    public ResponseEntity<ApiResponse<JournalEntryResponseDTO>> createEntry(
            @RequestParam String journalNumber,
            @RequestParam(required = false) String description,
            @RequestParam(required = false) TransactionType referenceType,
            @RequestParam(required = false) Long referenceId) {

        JournalEntry entry = journalEntryService.createEntry(journalNumber, description, referenceType, referenceId);
        JournalEntryResponseDTO dto = journalEntryMapper.toResponse(entry);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.success(HttpStatus.CREATED, "Journal entry created successfully", dto));
    }

    @GetMapping("/{id}")
    public ResponseEntity<ApiResponse<JournalEntryResponseDTO>> getEntryById(@PathVariable Long id) {
        JournalEntry entry = journalEntryService.getEntryById(id);
        JournalEntryResponseDTO dto = journalEntryMapper.toResponse(entry);
        return ResponseEntity.ok(ApiResponse.success(HttpStatus.OK, "Journal entry retrieved successfully", dto));
    }

    @PatchMapping("/{id}/post")
    @PreAuthorize("hasAnyRole('ADMIN', 'ACCOUNTANT')")
    public ResponseEntity<ApiResponse<JournalEntryResponseDTO>> postEntry(@PathVariable Long id) {
        JournalEntry entry = journalEntryService.postEntry(id);
        JournalEntryResponseDTO dto = journalEntryMapper.toResponse(entry);
        return ResponseEntity.ok(ApiResponse.success(HttpStatus.OK, "Journal entry posted successfully", dto));
    }

    @PatchMapping("/{id}/reverse")
    @PreAuthorize("hasAnyRole('ADMIN', 'ACCOUNTANT')")
    public ResponseEntity<ApiResponse<JournalEntryResponseDTO>> reverseEntry(@PathVariable Long id) {
        JournalEntry reversal = journalEntryService.reverseEntry(id);
        JournalEntryResponseDTO dto = journalEntryMapper.toResponse(reversal);
        return ResponseEntity.ok(ApiResponse.success(HttpStatus.OK, "Journal entry reversal created successfully", dto));
    }

    @GetMapping
    public ResponseEntity<ApiResponse<List<JournalEntryResponseDTO>>> getAllEntries() {
        List<JournalEntry> entries = journalEntryService.getAllEntries();
        List<JournalEntryResponseDTO> dtos = journalEntryMapper.toResponseList(entries);
        return ResponseEntity.ok(ApiResponse.success(HttpStatus.OK, "Journal entries retrieved successfully", dtos));
    }

    @GetMapping("/posted")
    public ResponseEntity<ApiResponse<List<JournalEntryResponseDTO>>> getPostedEntries() {
        List<JournalEntry> entries = journalEntryService.getPostedEntries();
        List<JournalEntryResponseDTO> dtos = journalEntryMapper.toResponseList(entries);
        return ResponseEntity.ok(ApiResponse.success(HttpStatus.OK, "Posted journal entries retrieved successfully", dtos));
    }

    @GetMapping("/draft")
    public ResponseEntity<ApiResponse<List<JournalEntryResponseDTO>>> getDraftEntries() {
        List<JournalEntry> entries = journalEntryService.getDraftEntries();
        List<JournalEntryResponseDTO> dtos = journalEntryMapper.toResponseList(entries);
        return ResponseEntity.ok(ApiResponse.success(HttpStatus.OK, "Draft journal entries retrieved successfully", dtos));
    }

    @GetMapping("/search")
    public ResponseEntity<ApiResponse<List<JournalEntryResponseDTO>>> searchEntries(@RequestParam String keyword) {
        List<JournalEntry> entries = journalEntryService.searchEntries(keyword);
        List<JournalEntryResponseDTO> dtos = journalEntryMapper.toResponseList(entries);
        return ResponseEntity.ok(ApiResponse.success(HttpStatus.OK, "Journal entries searched successfully", dtos));
    }

    @GetMapping("/{id}/balanced")
    public ResponseEntity<ApiResponse<Boolean>> isEntryBalanced(@PathVariable Long id) {
        Boolean isBalanced = journalEntryService.isEntryBalanced(id);
        return ResponseEntity.ok(ApiResponse.success(HttpStatus.OK, "Entry balance check", isBalanced));
    }

    @GetMapping("/{id}/lines")
    public ResponseEntity<ApiResponse<List<JournalEntryLineResponseDTO>>> getEntryLines(@PathVariable Long id) {
        List<JournalEntryLine> lines = journalEntryService.getEntryLines(id);
        List<JournalEntryLineResponseDTO> lineDtos = lines.stream()
                .map(journalEntryMapper::toLineResponse)
                .collect(Collectors.toList());
        return ResponseEntity.ok(ApiResponse.success(HttpStatus.OK, "Journal entry lines retrieved successfully", lineDtos));
    }
}