package com.ricemill.management.inventory.mapper;

import com.ricemill.management.inventory.dto.request.InventoryItemRequestDTO;
import com.ricemill.management.inventory.dto.response.InventoryItemResponseDTO;
import com.ricemill.management.inventory.entity.InventoryItem;
import com.ricemill.management.milling.enums.OwnershipType;
import lombok.RequiredArgsConstructor;
import org.modelmapper.ModelMapper;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Locale;

/**
 * Translates between the inventory item entity and its DTOs.
 *
 * <p>Request fields are copied explicitly rather than through {@link ModelMapper} so the
 * ledger-owned {@code currentStock} column can never be assigned from a request body, even by
 * accident.</p>
 */
@Component
@RequiredArgsConstructor
public class InventoryItemMapper {

    private static final int AMOUNT_SCALE = 2;

    private final ModelMapper modelMapper;

    public InventoryItem toEntity(InventoryItemRequestDTO request) {
        InventoryItem item = new InventoryItem();
        item.setItemCode(normalizeCode(request.getItemCode()));
        item.setItemName(request.getItemName().trim());
        item.setCategory(request.getCategory());
        item.setUnitOfMeasurement(request.getUnitOfMeasurement());
        item.setMinimumStockLevel(request.getMinimumStockLevel());
        item.setMaximumStockLevel(request.getMaximumStockLevel());
        item.setUnitCost(request.getUnitCost());

        // Ownership type: default to MILL_OWNED if not specified
        if (request.getOwnershipType() != null && !request.getOwnershipType().trim().isEmpty()) {
            item.setOwnershipType(com.ricemill.management.milling.enums.OwnershipType.valueOf(request.getOwnershipType().trim()));
        } else {
            item.setOwnershipType(com.ricemill.management.milling.enums.OwnershipType.MILL_OWNED);
        }

        // Opening stock, if any, is applied by the service as a recorded STOCK_IN movement.
        item.setCurrentStock(BigDecimal.ZERO);
        item.setActive(true);
        return item;
    }

    /**
     * Copies only the editable master-data fields onto an existing item. Stock and timestamps are
     * deliberately untouched.
     */
    public void updateEntity(InventoryItemRequestDTO request, InventoryItem item) {
        String code = normalizeCode(request.getItemCode());
        if (code != null) {
            item.setItemCode(code);
        }
        item.setItemName(request.getItemName().trim());
        item.setCategory(request.getCategory());
        item.setUnitOfMeasurement(request.getUnitOfMeasurement());
        item.setMinimumStockLevel(request.getMinimumStockLevel());
        item.setMaximumStockLevel(request.getMaximumStockLevel());
        item.setUnitCost(request.getUnitCost());
        if (request.getOwnershipType() != null && !request.getOwnershipType().trim().isEmpty()) {
            item.setOwnershipType(com.ricemill.management.milling.enums.OwnershipType.valueOf(request.getOwnershipType().trim()));
        }
    }

    public InventoryItemResponseDTO toResponse(InventoryItem item) {
        InventoryItemResponseDTO response = modelMapper.map(item, InventoryItemResponseDTO.class);

        BigDecimal stock = item.getCurrentStock() == null ? BigDecimal.ZERO : item.getCurrentStock();
        BigDecimal unitCost = item.getUnitCost() == null ? BigDecimal.ZERO : item.getUnitCost();
        BigDecimal minimum = item.getMinimumStockLevel() == null
                ? BigDecimal.ZERO : item.getMinimumStockLevel();

        response.setStockValue(stock.multiply(unitCost).setScale(AMOUNT_SCALE, RoundingMode.HALF_UP));
        response.setLowStock(stock.compareTo(minimum) <= 0);
        // Never expose a null ownership type to clients: the entity default is MILL_OWNED.
        OwnershipType ownership = item.getOwnershipType();
        if (ownership == null) {
            ownership = OwnershipType.MILL_OWNED;
        }
        response.setOwnershipType(ownership);
        return response;
    }

    /** Item codes are normalised to upper case so {@code itm-01} and {@code ITM-01} are one code. */
    public String normalizeCode(String itemCode) {
        if (itemCode == null) {
            return null;
        }
        String trimmed = itemCode.trim();
        return trimmed.isEmpty() ? null : trimmed.toUpperCase(Locale.ROOT);
    }
}
