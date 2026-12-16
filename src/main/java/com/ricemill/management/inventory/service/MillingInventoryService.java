package com.ricemill.management.inventory.service;

import com.ricemill.management.inventory.dto.response.MillingBatchInventoryResponseDTO;

/**
 * Bridge from the milling module into inventory.
 *
 * <p>Kept as its own service so {@code MillingBatchService} stays unaware of inventory: the
 * milling API keeps working exactly as before, and inventory decides when and how production
 * output is booked.</p>
 */
public interface MillingInventoryService {

    /**
     * Books the four outputs of a milling batch (head rice, broken rice, bran, husk) into the
     * inventory items configured for their categories.
     *
     * <p>Calling it more than once for the same batch is safe: the second call moves no stock and
     * reports {@code alreadyPosted = true}.</p>
     */
    MillingBatchInventoryResponseDTO postMillingBatchOutput(Long millingBatchId);
}
