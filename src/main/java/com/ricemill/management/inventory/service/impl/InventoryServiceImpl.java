package com.ricemill.management.inventory.service.impl;

import com.ricemill.management.common.exception.DuplicateItemCodeException;
import com.ricemill.management.common.exception.InsufficientStockException;
import com.ricemill.management.common.exception.ResourceNotFoundException;
import com.ricemill.management.inventory.dto.request.InventoryItemRequestDTO;
import com.ricemill.management.inventory.dto.request.StockAdjustmentRequestDTO;
import com.ricemill.management.inventory.dto.request.StockOperationRequestDTO;
import com.ricemill.management.inventory.dto.response.InventoryItemResponseDTO;
import com.ricemill.management.inventory.dto.response.InventoryTransactionResponseDTO;
import com.ricemill.management.inventory.dto.response.StockUpdateResponseDTO;
import com.ricemill.management.inventory.entity.InventoryItem;
import com.ricemill.management.inventory.entity.InventoryTransaction;
import com.ricemill.management.inventory.enums.InventoryCategory;
import com.ricemill.management.inventory.enums.ReferenceType;
import com.ricemill.management.inventory.enums.TransactionType;
import com.ricemill.management.inventory.mapper.InventoryItemMapper;
import com.ricemill.management.inventory.mapper.InventoryTransactionMapper;
import com.ricemill.management.inventory.repository.InventoryItemRepository;
import com.ricemill.management.inventory.repository.InventoryTransactionRepository;
import com.ricemill.management.inventory.service.InventoryService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.util.List;

/**
 * Inventory rules: item master data, stock movements and the movement ledger.
 *
 * <p>Stock is never assigned directly. {@link #addStock}, {@link #reduceStock} and
 * {@link #adjustStock} all mutate {@code currentStock} and insert the matching
 * {@link InventoryTransaction} inside one transaction, so a crash between the two writes rolls
 * both back and the stock level can always be rebuilt from the ledger.</p>
 *
 * <p>Movements load the item under a pessimistic write lock, which serialises concurrent
 * stock-outs on the same item and keeps the "enough stock" check trustworthy.</p>
 */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class InventoryServiceImpl implements InventoryService {

    private static final String ITEM_RESOURCE = "InventoryItem";
    private static final String ITEM_CODE_PREFIX = "ITM";
    private static final int QUANTITY_SCALE = 3;
    private static final int AMOUNT_SCALE = 2;

    private final InventoryItemRepository inventoryItemRepository;
    private final InventoryTransactionRepository inventoryTransactionRepository;
    private final InventoryItemMapper inventoryItemMapper;
    private final InventoryTransactionMapper inventoryTransactionMapper;

    @Override
    @Transactional
    public InventoryItemResponseDTO createInventoryItem(InventoryItemRequestDTO request) {
        String requestedCode = inventoryItemMapper.normalizeCode(request.getItemCode());
        if (requestedCode != null && inventoryItemRepository.existsByItemCode(requestedCode)) {
            throw new DuplicateItemCodeException(requestedCode);
        }

        InventoryItem item = inventoryItemMapper.toEntity(request);
        item.setItemCode(requestedCode != null ? requestedCode : generateItemCode());
        validateStockLevels(item);

        InventoryItem saved = inventoryItemRepository.save(item);

        // Opening stock is booked like any other intake so the item's ledger explains its balance.
        BigDecimal openingStock = scaleQuantity(request.getOpeningStock());
        if (openingStock.compareTo(BigDecimal.ZERO) > 0) {
            applyMovement(
                    saved,
                    TransactionType.STOCK_IN,
                    openingStock,
                    saved.getUnitCost(),
                    ReferenceType.MANUAL,
                    null,
                    "Opening stock",
                    false);
            // Flush so @PreUpdate refreshes updatedAt before it is mapped into the response.
            saved = inventoryItemRepository.saveAndFlush(saved);
        }
        return inventoryItemMapper.toResponse(saved);
    }

    @Override
    public List<InventoryItemResponseDTO> getAllInventoryItems() {
        return inventoryItemRepository.findByActiveTrue().stream()
                .map(inventoryItemMapper::toResponse)
                .toList();
    }

    @Override
    public InventoryItemResponseDTO getInventoryItemById(Long id) {
        return inventoryItemMapper.toResponse(findActiveItem(id));
    }

    @Override
    @Transactional
    public InventoryItemResponseDTO updateInventoryItem(Long id, InventoryItemRequestDTO request) {
        InventoryItem item = findActiveItem(id);

        String requestedCode = inventoryItemMapper.normalizeCode(request.getItemCode());
        if (requestedCode != null
                && inventoryItemRepository.existsByItemCodeAndIdNot(requestedCode, id)) {
            throw new DuplicateItemCodeException(requestedCode);
        }

        // currentStock, openingStock and timestamps are not copied: stock only moves through the
        // ledger operations below.
        inventoryItemMapper.updateEntity(request, item);
        validateStockLevels(item);

        return inventoryItemMapper.toResponse(inventoryItemRepository.saveAndFlush(item));
    }

    @Override
    @Transactional
    public InventoryItemResponseDTO deactivateInventoryItem(Long id) {
        InventoryItem item = findActiveItem(id);
        item.setActive(false);

        return inventoryItemMapper.toResponse(inventoryItemRepository.saveAndFlush(item));
    }

    @Override
    @Transactional
    public StockUpdateResponseDTO addStock(Long itemId, StockOperationRequestDTO request) {
        InventoryItem item = findActiveItemForUpdate(itemId);
        BigDecimal previousStock = item.getCurrentStock();

        InventoryTransaction transaction = applyMovement(
                item,
                TransactionType.STOCK_IN,
                request.getQuantity(),
                request.getUnitCost(),
                resolveReferenceType(request.getReferenceType(), ReferenceType.MANUAL),
                request.getReferenceId(),
                request.getNotes(),
                true);

        return new StockUpdateResponseDTO(
                inventoryItemMapper.toResponse(item),
                inventoryTransactionMapper.toResponse(transaction),
                previousStock);
    }

    @Override
    @Transactional
    public StockUpdateResponseDTO reduceStock(Long itemId, StockOperationRequestDTO request) {
        InventoryItem item = findActiveItemForUpdate(itemId);
        BigDecimal previousStock = item.getCurrentStock();

        InventoryTransaction transaction = applyMovement(
                item,
                TransactionType.STOCK_OUT,
                request.getQuantity(),
                request.getUnitCost(),
                resolveReferenceType(request.getReferenceType(), ReferenceType.MANUAL),
                request.getReferenceId(),
                request.getNotes(),
                false);

        return new StockUpdateResponseDTO(
                inventoryItemMapper.toResponse(item),
                inventoryTransactionMapper.toResponse(transaction),
                previousStock);
    }

    @Override
    @Transactional
    public StockUpdateResponseDTO adjustStock(Long itemId, StockAdjustmentRequestDTO request) {
        InventoryItem item = findActiveItemForUpdate(itemId);
        BigDecimal previousStock = item.getCurrentStock();
        BigDecimal newQuantity = scaleQuantity(request.getNewQuantity());

        BigDecimal difference = newQuantity.subtract(previousStock);
        if (difference.compareTo(BigDecimal.ZERO) == 0) {
            throw new IllegalArgumentException(
                    "New quantity (%s) equals the current stock of item '%s'; nothing to adjust"
                            .formatted(newQuantity, item.getItemCode()));
        }

        // A physical count is authoritative, so an adjustment may raise stock above the maximum
        // level (it is a planning target, not a physical limit). Reductions can never go negative.
        BigDecimal resultingStock = previousStock.add(difference);
        if (resultingStock.compareTo(BigDecimal.ZERO) < 0) {
            throw new InsufficientStockException(item.getItemCode(), previousStock, difference.abs());
        }

        item.setCurrentStock(resultingStock.setScale(QUANTITY_SCALE, RoundingMode.HALF_UP));
        inventoryItemRepository.saveAndFlush(item);

        InventoryTransaction transaction = recordTransaction(
                item,
                TransactionType.ADJUSTMENT,
                difference.abs(),
                request.getUnitCost(),
                ReferenceType.ADJUSTMENT,
                null,
                request.getReason().trim());

        return new StockUpdateResponseDTO(
                inventoryItemMapper.toResponse(item),
                inventoryTransactionMapper.toResponse(transaction),
                previousStock);
    }

    @Override
    public InventoryItemResponseDTO getCurrentStock(Long itemId) {
        return inventoryItemMapper.toResponse(findActiveItem(itemId));
    }

    @Override
    public List<InventoryItemResponseDTO> getLowStockItems() {
        return inventoryItemRepository.findLowStockItems().stream()
                .map(inventoryItemMapper::toResponse)
                .toList();
    }

    @Override
    public List<InventoryItemResponseDTO> searchItemsByName(String itemName) {
        if (itemName == null || itemName.isBlank()) {
            throw new IllegalArgumentException("Search item name must not be blank");
        }

        return inventoryItemRepository.findByItemNameContainingIgnoreCaseAndActiveTrue(itemName.trim())
                .stream()
                .map(inventoryItemMapper::toResponse)
                .toList();
    }

    @Override
    public List<InventoryItemResponseDTO> getItemsByCategory(InventoryCategory category) {
        if (category == null) {
            throw new IllegalArgumentException("Category is required");
        }

        return inventoryItemRepository.findByCategoryAndActiveTrue(category).stream()
                .map(inventoryItemMapper::toResponse)
                .toList();
    }

    @Override
    public List<InventoryTransactionResponseDTO> getTransactionsByItemId(Long itemId) {
        // History stays readable after deactivation, so existence is checked without the active flag.
        if (!inventoryItemRepository.existsById(itemId)) {
            throw ResourceNotFoundException.of(ITEM_RESOURCE, "id", itemId);
        }

        return inventoryTransactionRepository
                .findByInventoryItemIdOrderByTransactionDateDescIdDesc(itemId).stream()
                .map(inventoryTransactionMapper::toResponse)
                .toList();
    }

    /**
     * Applies one movement to an item that is already locked and persists the matching ledger row.
     *
     * @param enforceMaximumStockLevel true for manual intakes, which must respect the configured
     *                                 capacity; production-driven intakes bypass the ceiling
     * @return the persisted transaction
     */
    private InventoryTransaction applyMovement(InventoryItem item,
                                               TransactionType transactionType,
                                               BigDecimal requestedQuantity,
                                               BigDecimal requestedUnitCost,
                                               ReferenceType referenceType,
                                               Long referenceId,
                                               String notes,
                                               boolean enforceMaximumStockLevel) {
        BigDecimal quantity = requirePositiveQuantity(requestedQuantity);
        BigDecimal previousStock = defaultZero(item.getCurrentStock());

        BigDecimal newStock = transactionType == TransactionType.STOCK_OUT
                ? previousStock.subtract(quantity)
                : previousStock.add(quantity);

        if (newStock.compareTo(BigDecimal.ZERO) < 0) {
            throw new InsufficientStockException(item.getItemCode(), previousStock, quantity);
        }
        if (enforceMaximumStockLevel
                && item.getMaximumStockLevel() != null
                && newStock.compareTo(item.getMaximumStockLevel()) > 0) {
            throw new IllegalArgumentException(
                    "Adding %s %s to item '%s' would raise stock to %s, above the maximum stock level %s"
                            .formatted(quantity, item.getUnitOfMeasurement(),
                                    item.getItemCode(), newStock, item.getMaximumStockLevel()));
        }

        item.setCurrentStock(newStock.setScale(QUANTITY_SCALE, RoundingMode.HALF_UP));
        inventoryItemRepository.saveAndFlush(item);

        return recordTransaction(
                item, transactionType, quantity, requestedUnitCost, referenceType, referenceId, notes);
    }

    private InventoryTransaction recordTransaction(InventoryItem item,
                                                   TransactionType transactionType,
                                                   BigDecimal quantity,
                                                   BigDecimal requestedUnitCost,
                                                   ReferenceType referenceType,
                                                   Long referenceId,
                                                   String notes) {
        // A movement without an explicit cost is valued at the item's current rate.
        BigDecimal unitCost = requestedUnitCost == null
                ? defaultZero(item.getUnitCost())
                : requestedUnitCost.setScale(AMOUNT_SCALE, RoundingMode.HALF_UP);

        InventoryTransaction transaction = new InventoryTransaction();
        transaction.setInventoryItem(item);
        transaction.setTransactionType(transactionType);
        transaction.setQuantity(quantity);
        transaction.setUnitCost(unitCost);
        transaction.setTotalCost(quantity.multiply(unitCost).setScale(AMOUNT_SCALE, RoundingMode.HALF_UP));
        transaction.setTransactionDate(LocalDateTime.now());
        transaction.setReferenceType(referenceType);
        transaction.setReferenceId(referenceId);
        transaction.setNotes(notes == null ? null : notes.trim());

        return inventoryTransactionRepository.save(transaction);
    }

    /** Minimum and maximum levels must describe a usable range. */
    private void validateStockLevels(InventoryItem item) {
        BigDecimal minimum = require(item.getMinimumStockLevel(), "Minimum stock level");
        BigDecimal maximum = require(item.getMaximumStockLevel(), "Maximum stock level");

        if (minimum.compareTo(BigDecimal.ZERO) < 0) {
            throw new IllegalArgumentException("Minimum stock level must be greater than or equal to zero");
        }
        if (maximum.compareTo(BigDecimal.ZERO) <= 0) {
            throw new IllegalArgumentException("Maximum stock level must be greater than zero");
        }
        if (maximum.compareTo(minimum) < 0) {
            throw new IllegalArgumentException(
                    "Maximum stock level (%s) must not be less than minimum stock level (%s)"
                            .formatted(maximum, minimum));
        }
    }

    private InventoryItem findActiveItem(Long id) {
        return inventoryItemRepository.findByIdAndActiveTrue(id)
                .orElseThrow(() -> ResourceNotFoundException.of(ITEM_RESOURCE, "id", id));
    }

    private InventoryItem findActiveItemForUpdate(Long id) {
        return inventoryItemRepository.findByIdAndActiveTrueForUpdate(id)
                .orElseThrow(() -> ResourceNotFoundException.of(ITEM_RESOURCE, "id", id));
    }

    private ReferenceType resolveReferenceType(ReferenceType requested, ReferenceType fallback) {
        return requested == null ? fallback : requested;
    }

    private BigDecimal requirePositiveQuantity(BigDecimal quantity) {
        BigDecimal scaled = scaleQuantity(require(quantity, "Quantity"));
        if (scaled.compareTo(BigDecimal.ZERO) <= 0) {
            throw new IllegalArgumentException("Quantity must be greater than zero");
        }
        return scaled;
    }

    private BigDecimal scaleQuantity(BigDecimal quantity) {
        return defaultZero(quantity).setScale(QUANTITY_SCALE, RoundingMode.HALF_UP);
    }

    private BigDecimal require(BigDecimal value, String fieldName) {
        if (value == null) {
            throw new IllegalArgumentException(fieldName + " is required");
        }
        return value;
    }

    private BigDecimal defaultZero(BigDecimal value) {
        return value == null ? BigDecimal.ZERO : value;
    }

    /**
     * Produces the next sequential code, e.g. {@code ITM000001}. The loop covers gaps left by
     * rolled-back transactions; the unique database constraint remains the final guarantee.
     */
    private String generateItemCode() {
        String prefix = ITEM_CODE_PREFIX;

        long sequence = inventoryItemRepository
                .findTopByItemCodeStartingWithOrderByItemCodeDesc(prefix)
                .map(item -> parseSequence(item.getItemCode(), prefix) + 1)
                .orElse(1L);

        String candidate = "%s%06d".formatted(prefix, sequence);
        while (inventoryItemRepository.existsByItemCode(candidate)) {
            sequence++;
            candidate = "%s%06d".formatted(prefix, sequence);
        }
        return candidate;
    }

    private long parseSequence(String itemCode, String prefix) {
        try {
            return Long.parseLong(itemCode.substring(prefix.length()));
        } catch (NumberFormatException ex) {
            return 0L;
        }
    }
}
