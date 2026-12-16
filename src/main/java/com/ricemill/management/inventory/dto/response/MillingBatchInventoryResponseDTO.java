package com.ricemill.management.inventory.dto.response;

import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.util.List;

/**
 * Result of posting a milling batch into inventory.
 *
 * <p>{@code alreadyPosted} is {@code true} when the batch had been posted before, in which case no
 * stock was moved again and {@code transactions} lists the movements already on record. That makes
 * a repeated POST safe to call from a retrying client or a scheduled job.</p>
 */
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class MillingBatchInventoryResponseDTO {

    private Long millingBatchId;
    private String batchCode;
    private boolean alreadyPosted;
    private int itemsPosted;
    private List<InventoryTransactionResponseDTO> transactions;
}
