package com.ricemill.management.inventory.dto.response;

import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.math.BigDecimal;

/**
 * Result of a stock-in, stock-out or adjustment: the item after the movement plus the ledger
 * entry that was written for it.
 */
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class StockUpdateResponseDTO {

    private InventoryItemResponseDTO item;

    private InventoryTransactionResponseDTO transaction;

    /** Stock on record before the movement; lets a client show the delta without a second call. */
    private BigDecimal previousStock;
}
