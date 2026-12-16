package com.ricemill.management.inventory.service.impl;

import com.ricemill.management.common.exception.ResourceNotFoundException;
import com.ricemill.management.inventory.dto.response.InventoryTransactionResponseDTO;
import com.ricemill.management.inventory.dto.response.MillingBatchInventoryResponseDTO;
import com.ricemill.management.inventory.entity.InventoryItem;
import com.ricemill.management.inventory.entity.InventoryTransaction;
import com.ricemill.management.inventory.enums.InventoryCategory;
import com.ricemill.management.inventory.enums.ReferenceType;
import com.ricemill.management.inventory.enums.TransactionType;
import com.ricemill.management.inventory.enums.UnitOfMeasurement;
import com.ricemill.management.inventory.mapper.InventoryTransactionMapper;
import com.ricemill.management.inventory.repository.InventoryItemRepository;
import com.ricemill.management.inventory.repository.InventoryTransactionRepository;
import com.ricemill.management.inventory.service.MillingInventoryService;
import com.ricemill.management.milling.entity.MillingBatch;
import com.ricemill.management.milling.repository.MillingBatchRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Books a finished milling batch into inventory.
 *
 * <p>Each of the batch's four outputs is added to the active item configured for its category,
 * as one {@code STOCK_IN} transaction referencing the batch
 * ({@link ReferenceType#MILLING}, batch id). That reference is what makes the operation
 * idempotent: the ledger's unique constraint and the pre-check below guarantee a batch can never
 * be booked twice, no matter how often a client or job retries the call.</p>
 *
 * <p>Two deliberate differences from a manual stock-in: milling output is a production fact, so
 * it is not blocked by the item's maximum stock level, and a batch whose output for a category is
 * zero simply produces no movement for it.</p>
 */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class MillingInventoryServiceImpl implements MillingInventoryService {

    private static final String BATCH_RESOURCE = "MillingBatch";
    private static final int QUANTITY_SCALE = 3;
    private static final int AMOUNT_SCALE = 2;
    private static final BigDecimal KG_PER_QUINTAL = BigDecimal.valueOf(100);

    private final MillingBatchRepository millingBatchRepository;
    private final InventoryItemRepository inventoryItemRepository;
    private final InventoryTransactionRepository inventoryTransactionRepository;
    private final InventoryTransactionMapper inventoryTransactionMapper;

    @Override
    @Transactional
    public MillingBatchInventoryResponseDTO postMillingBatchOutput(Long millingBatchId) {
        MillingBatch batch = millingBatchRepository.findByIdAndActiveTrue(millingBatchId)
                .orElseThrow(() -> ResourceNotFoundException.of(BATCH_RESOURCE, "id", millingBatchId));

        if (inventoryTransactionRepository
                .existsByReferenceTypeAndReferenceId(ReferenceType.MILLING, millingBatchId)) {
            return alreadyPostedResponse(batch);
        }

        Map<InventoryCategory, BigDecimal> outputs = new LinkedHashMap<>();
        outputs.put(InventoryCategory.HEAD_RICE, batch.getHeadRiceWeight());
        outputs.put(InventoryCategory.BROKEN_RICE, batch.getBrokenRiceWeight());
        outputs.put(InventoryCategory.RICE_BRAN, batch.getBranWeight());
        outputs.put(InventoryCategory.RICE_HUSK, batch.getHuskWeight());

        List<InventoryTransactionResponseDTO> posted = new ArrayList<>();

        for (Map.Entry<InventoryCategory, BigDecimal> output : outputs.entrySet()) {
            BigDecimal weightInKg = output.getValue();
            if (weightInKg == null || weightInKg.compareTo(BigDecimal.ZERO) <= 0) {
                continue;
            }

            InventoryItem item = lockItemForPosting(output.getKey(), batch);

            InventoryTransaction transaction = new InventoryTransaction();
            transaction.setInventoryItem(item);
            transaction.setTransactionType(TransactionType.STOCK_IN);
            transaction.setQuantity(toItemUnit(weightInKg, item, batch.getBatchCode()));
            transaction.setUnitCost(defaultZero(item.getUnitCost()).setScale(AMOUNT_SCALE, RoundingMode.HALF_UP));
            transaction.setTotalCost(transaction.getQuantity().multiply(transaction.getUnitCost())
                    .setScale(AMOUNT_SCALE, RoundingMode.HALF_UP));
            transaction.setTransactionDate(LocalDateTime.now());
            transaction.setReferenceType(ReferenceType.MILLING);
            transaction.setReferenceId(batch.getId());
            transaction.setNotes(("Milling output of batch %s (%s)")
                    .formatted(batch.getBatchCode(), output.getKey()));

            item.setCurrentStock(defaultZero(item.getCurrentStock()).add(transaction.getQuantity())
                    .setScale(QUANTITY_SCALE, RoundingMode.HALF_UP));
            inventoryItemRepository.saveAndFlush(item);
            posted.add(inventoryTransactionMapper.toResponse(inventoryTransactionRepository.save(transaction)));
        }

        return new MillingBatchInventoryResponseDTO(
                batch.getId(), batch.getBatchCode(), false, posted.size(), posted);
    }

    private MillingBatchInventoryResponseDTO alreadyPostedResponse(MillingBatch batch) {
        List<InventoryTransactionResponseDTO> existing = inventoryTransactionRepository
                .findByReferenceTypeAndReferenceIdOrderByIdAsc(ReferenceType.MILLING, batch.getId())
                .stream()
                .map(inventoryTransactionMapper::toResponse)
                .toList();

        return new MillingBatchInventoryResponseDTO(
                batch.getId(), batch.getBatchCode(), true, 0, existing);
    }

    /**
     * Loads the destination item for a category under a write lock, so concurrent postings for the
     * same item cannot lose an increment.
     */
    private InventoryItem lockItemForPosting(InventoryCategory category, MillingBatch batch) {
        List<InventoryItem> items = inventoryItemRepository.findActiveByCategoryForUpdate(category);

        if (items.isEmpty()) {
            throw new ResourceNotFoundException(
                    "No active inventory item is configured for category '%s'; create one before posting milling batch '%s'"
                            .formatted(category, batch.getBatchCode()));
        }
        return items.get(0);
    }

    /**
     * Converts a weight in kilograms into the item's unit. Milling output is a weight, so an item
     * counted in bags or pieces cannot receive it.
     */
    private BigDecimal toItemUnit(BigDecimal weightInKg, InventoryItem item, String batchCode) {
        UnitOfMeasurement unit = item.getUnitOfMeasurement();

        if (unit == null || !unit.isWeightBased()) {
            throw new IllegalArgumentException(
                    "Inventory item '%s' is measured in %s; milling output of batch '%s' is a weight and can only be posted to a KG or QUINTAL item"
                            .formatted(item.getItemCode(), unit, batchCode));
        }

        return unit == UnitOfMeasurement.QUINTAL
                ? weightInKg.divide(KG_PER_QUINTAL, QUANTITY_SCALE, RoundingMode.HALF_UP)
                : weightInKg.setScale(QUANTITY_SCALE, RoundingMode.HALF_UP);
    }

    private BigDecimal defaultZero(BigDecimal value) {
        return value == null ? BigDecimal.ZERO : value;
    }
}
