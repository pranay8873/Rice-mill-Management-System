package com.ricemill.management.accounting.controller;

import com.ricemill.management.accounting.entity.JournalEntry;
import com.ricemill.management.accounting.entity.JournalEntryLine;
import com.ricemill.management.accounting.enums.TransactionType;
import com.ricemill.management.accounting.service.JournalEntryService;
import com.ricemill.management.common.response.ApiResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/v1/accounting/journal-entries")
@RequiredArgsConstructor
public class JournalEntryController {

    private final JournalEntryService journalEntryService;

    @PostMapping
    public ResponseEntity<ApiResponse<JournalEntry>> createEntry(
            @RequestParam String journalNumber,
            @RequestParam(required = false) String description,
            @RequestParam(required = false) TransactionType referenceType,
            @RequestParam(required = false) Long referenceId) {

        JournalEntry entry = journalEntryService.createEntry(journalNumber, description, referenceType, referenceId);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.success(HttpStatus.CREATED, "Journal entry created successfully", entry));
    }

    @GetMapping("/{id}")
    public ResponseEntity<ApiResponse<JournalEntry>> getEntryById(@PathVariable Long id) {
        JournalEntry entry = journalEntryService.getEntryById(id);
        return ResponseEntity.ok(ApiResponse.success(HttpStatus.OK, "Journal entry retrieved successfully", entry));
    }

    @PatchMapping("/{id}/post")
    public ResponseEntity<ApiResponse<JournalEntry>> postEntry(@PathVariable Long id) {
        JournalEntry entry = journalEntryService.postEntry(id);
        return ResponseEntity.ok(ApiResponse.success(HttpStatus.OK, "Journal entry posted successfully", entry));
    }

    @PatchMapping("/{id}/reverse")
    public ResponseEntity<ApiResponse<JournalEntry>> reverseEntry(@PathVariable Long id) {
        JournalEntry reversal = journalEntryService.reverseEntry(id);
        return ResponseEntity.ok(ApiResponse.success(HttpStatus.OK, "Journal entry reversal created successfully", reversal));
    }

    @GetMapping
    public ResponseEntity<ApiResponse<List<JournalEntry>>> getAllEntries() {
        List<JournalEntry> entries = journalEntryService.getAllEntries();
        return ResponseEntity.ok(ApiResponse.success(HttpStatus.OK, "Journal entries retrieved successfully", entries));
    }

    @GetMapping("/posted")
    public ResponseEntity<ApiResponse<List<JournalEntry>>> getPostedEntries() {
        List<JournalEntry> entries = journalEntryService.getPostedEntries();
        return ResponseEntity.ok(ApiResponse.success(HttpStatus.OK, "Posted journal entries retrieved successfully", entries));
    }

    @GetMapping("/draft")
    public ResponseEntity<ApiResponse<List<JournalEntry>>> getDraftEntries() {
        List<JournalEntry> entries = journalEntryService.getDraftEntries();
        return ResponseEntity.ok(ApiResponse.success(HttpStatus.OK, "Draft journal entries retrieved successfully", entries));
    }

    @GetMapping("/search")
    public ResponseEntity<ApiResponse<List<JournalEntry>>> searchEntries(@RequestParam String keyword) {
        List<JournalEntry> entries = journalEntryService.searchEntries(keyword);
        return ResponseEntity.ok(ApiResponse.success(HttpStatus.OK, "Journal entries searched successfully", entries));
    }

    @GetMapping("/{id}/balanced")
    public ResponseEntity<ApiResponse<Boolean>> isEntryBalanced(@PathVariable Long id) {
        Boolean isBalanced = journalEntryService.isEntryBalanced(id);
        return ResponseEntity.ok(ApiResponse.success(HttpStatus.OK, "Entry balance check", isBalanced));
    }

    @GetMapping("/{id}/lines")
    public ResponseEntity<ApiResponse<List<JournalEntryLine>>> getEntryLines(@PathVariable Long id) {
        List<JournalEntryLine> lines = journalEntryService.getEntryLines(id);
        return ResponseEntity.ok(ApiResponse.success(HttpStatus.OK, "Journal entry lines retrieved successfully", lines));
    }
}