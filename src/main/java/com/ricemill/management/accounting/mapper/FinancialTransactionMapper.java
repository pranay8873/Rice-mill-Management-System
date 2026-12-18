package com.ricemill.management.accounting.mapper;

import com.ricemill.management.accounting.dto.response.FinancialTransactionResponseDTO;
import com.ricemill.management.accounting.entity.FinancialTransaction;
import org.springframework.stereotype.Component;

@Component
public class FinancialTransactionMapper {

    public FinancialTransactionResponseDTO toResponse(FinancialTransaction transaction) {
        FinancialTransactionResponseDTO dto = new FinancialTransactionResponseDTO();
        dto.setId(transaction.getId());
        dto.setTransactionNumber(transaction.getTransactionNumber());
        dto.setTransactionDate(transaction.getTransactionDate());
        dto.setTransactionType(transaction.getTransactionType());
        if (transaction.getAccount() != null) {
            dto.setAccountId(transaction.getAccount().getId());
            dto.setAccountCode(transaction.getAccount().getAccountCode());
            dto.setAccountName(transaction.getAccount().getAccountName());
        }
        dto.setAmount(transaction.getAmount());
        dto.setDescription(transaction.getDescription());
        dto.setReferenceType(transaction.getReferenceType());
        dto.setReferenceId(transaction.getReferenceId());
        dto.setPaymentMethod(transaction.getPaymentMethod());
        dto.setNotes(transaction.getNotes());
        dto.setCreatedAt(transaction.getCreatedAt());
        return dto;
    }
}