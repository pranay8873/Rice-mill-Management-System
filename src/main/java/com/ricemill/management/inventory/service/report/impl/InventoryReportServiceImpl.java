package com.ricemill.management.inventory.service.report.impl;

import com.ricemill.management.inventory.dto.response.InventoryItemResponseDTO;
import com.ricemill.management.inventory.dto.report.InventorySummaryDTO;
import com.ricemill.management.inventory.dto.report.InventoryMovementDTO;
import com.ricemill.management.inventory.entity.InventoryItem;
import com.ricemill.management.inventory.enums.InventoryCategory;
import com.ricemill.management.inventory.repository.InventoryItemRepository;
import com.ricemill.management.inventory.service.report.InventoryReportService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.util.List;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class InventoryReportServiceImpl implements InventoryReportService {

    private static final int QUANTITY_SCALE = 3;
    private static final int AMOUNT_SCALE = 2;

    private final InventoryItemRepository inventoryItemRepository;

    @Override
    public InventorySummaryDTO getInventorySummary() {
        long totalItems = inventoryItemRepository.findByActiveTrue().size();
        long lowStockItemsCount = inventoryItemRepository.findLowStockItems().size();

        // Calculate total stock value using unit cost * current stock
        BigDecimal totalStockValue = BigDecimal.ZERO;
        BigDecimal totalMinimumStock = BigDecimal.ZERO;
        BigDecimal totalMaximumStock = BigDecimal.ZERO;

        List<InventoryItem> items = inventoryItemRepository.findByActiveTrue();
        for (InventoryItem item : items) {
            if (item.getUnitCost() != null) {
                BigDecimal itemValue = item.getUnitCost().multiply(item.getCurrentStock())
                        .setScale(AMOUNT_SCALE, RoundingMode.HALF_UP);
                totalStockValue = totalStockValue.add(itemValue);
            }
            if (item.getMinimumStockLevel() != null) {
                totalMinimumStock = totalMinimumStock.add(item.getMinimumStockLevel());
            }
            if (item.getMaximumStockLevel() != null) {
                totalMaximumStock = totalMaximumStock.add(item.getMaximumStockLevel());
            }
        }

        return new InventorySummaryDTO(
                totalItems,
                lowStockItemsCount,
                totalStockValue.setScale(AMOUNT_SCALE, RoundingMode.HALF_UP),
                totalMinimumStock.setScale(QUANTITY_SCALE, RoundingMode.HALF_UP),
                totalMaximumStock.setScale(QUANTITY_SCALE, RoundingMode.HALF_UP)
        );
    }

    @Override
    public List<InventoryItemResponseDTO> getLowStockItems() {
        return inventoryItemRepository.findLowStockItems().stream()
                .map(item -> new InventoryItemResponseDTO(
                        item.getId(),
                        item.getItemCode(),
                        item.getItemName(),
                        item.getCategory(),
                        item.getOwnershipType(),
                        item.getUnitOfMeasurement(),
                        item.getCurrentStock(),
                        item.getMinimumStockLevel(),
                        item.getMaximumStockLevel(),
                        item.getUnitCost(),
                        BigDecimal.ZERO,
                        item.getMinimumStockLevel() != null && item.getCurrentStock().compareTo(item.getMinimumStockLevel()) <= 0,
                        item.getActive(),
                        item.getCreatedAt(),
                        item.getUpdatedAt()))
                .collect(Collectors.toList());
    }

    @Override
    public List<InventoryMovementDTO> getInventoryMovementsByDateRange(LocalDateTime startDate, LocalDateTime endDate) {
        // This would require accessing the InventoryTransaction repository
        // For now, return empty list as a placeholder
        return java.util.Collections.emptyList();
    }

    @Override
    public BigDecimal getStockInSummary(LocalDateTime startDate, LocalDateTime endDate) {
        // Placeholder - would query InventoryTransaction for STOCK_IN type
        return BigDecimal.ZERO;
    }

    @Override
    public BigDecimal getStockOutSummary(LocalDateTime startDate, LocalDateTime endDate) {
        // Placeholder - would query InventoryTransaction for STOCK_OUT type
        return BigDecimal.ZERO;
    }
}