package com.ricemill.management.inventory.mapper;

import com.ricemill.management.inventory.dto.response.InventoryTransactionResponseDTO;
import com.ricemill.management.inventory.entity.InventoryTransaction;
import lombok.RequiredArgsConstructor;
import org.modelmapper.ModelMapper;
import org.springframework.stereotype.Component;

/**
 * Translates a stock movement entity into its response, adding the item snapshot the client needs
 * to read the ledger without a second request.
 */
@Component
@RequiredArgsConstructor
public class InventoryTransactionMapper {

    private final ModelMapper modelMapper;

    public InventoryTransactionResponseDTO toResponse(InventoryTransaction transaction) {
        InventoryTransactionResponseDTO response =
                modelMapper.map(transaction, InventoryTransactionResponseDTO.class);

        if (transaction.getInventoryItem() != null) {
            response.setInventoryItemId(transaction.getInventoryItem().getId());
            response.setItemCode(transaction.getInventoryItem().getItemCode());
            response.setItemName(transaction.getInventoryItem().getItemName());
        }
        return response;
    }
}
