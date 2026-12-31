package com.ricemill.management.inventory.service.report;

import com.ricemill.management.config.ModelMapperConfig;
import com.ricemill.management.inventory.dto.report.InventorySummaryDTO;
import com.ricemill.management.inventory.dto.response.InventoryItemResponseDTO;
import com.ricemill.management.inventory.entity.InventoryItem;
import com.ricemill.management.inventory.enums.InventoryCategory;
import com.ricemill.management.inventory.enums.UnitOfMeasurement;
import com.ricemill.management.inventory.mapper.InventoryItemMapper;
import com.ricemill.management.inventory.repository.InventoryItemRepository;
import com.ricemill.management.inventory.service.report.impl.InventoryReportServiceImpl;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class InventoryReportServiceImplTest {

    @Mock
    private InventoryItemRepository inventoryItemRepository;

    private InventoryReportServiceImpl reportService;

    @BeforeEach
    void setUp() {
        InventoryItemMapper mapper = new InventoryItemMapper(new ModelMapperConfig().modelMapper());
        reportService = new InventoryReportServiceImpl(inventoryItemRepository, mapper);
    }

    @Test
    void getLowStockItems_calculatesStockValueAndHandlesNullStock() {
        InventoryItem item = new InventoryItem();
        item.setId(1L);
        item.setItemCode("ITM-001");
        item.setItemName("Raw Paddy");
        item.setCategory(InventoryCategory.PADDY);
        item.setUnitOfMeasurement(UnitOfMeasurement.KG);
        item.setCurrentStock(new BigDecimal("12.500"));
        item.setMinimumStockLevel(new BigDecimal("20.000"));
        item.setMaximumStockLevel(new BigDecimal("500.000"));
        item.setUnitCost(new BigDecimal("30.00"));
        item.setActive(true);

        InventoryItem nullStock = new InventoryItem();
        nullStock.setId(2L);
        nullStock.setItemCode("ITM-002");
        nullStock.setItemName("Bran");
        nullStock.setCategory(InventoryCategory.RICE_BRAN);
        nullStock.setUnitOfMeasurement(UnitOfMeasurement.KG);
        nullStock.setCurrentStock(null);
        nullStock.setMinimumStockLevel(new BigDecimal("10.000"));
        nullStock.setUnitCost(new BigDecimal("15.00"));
        nullStock.setActive(true);

        when(inventoryItemRepository.findLowStockItems()).thenReturn(List.of(item, nullStock));

        List<InventoryItemResponseDTO> result = reportService.getLowStockItems();

        assertEquals(2, result.size());
        assertEquals(0, result.get(0).getStockValue().compareTo(new BigDecimal("375.00")));
        assertTrue(result.get(0).isLowStock());
        assertEquals(0, result.get(1).getStockValue().compareTo(BigDecimal.ZERO));
        assertTrue(result.get(1).isLowStock());
    }

    @Test
    void getInventorySummary_handlesNullCurrentStockSafely() {
        InventoryItem item = new InventoryItem();
        item.setCurrentStock(null);
        item.setUnitCost(new BigDecimal("25.00"));
        item.setMinimumStockLevel(new BigDecimal("5.000"));
        item.setMaximumStockLevel(new BigDecimal("100.000"));

        when(inventoryItemRepository.findByActiveTrue()).thenReturn(List.of(item));
        when(inventoryItemRepository.findLowStockItems()).thenReturn(List.of(item));

        InventorySummaryDTO summary = reportService.getInventorySummary();

        assertEquals(1L, summary.getTotalItems());
        assertEquals(1L, summary.getLowStockItemsCount());
        assertEquals(0, summary.getTotalStockValue().compareTo(BigDecimal.ZERO));
    }
}
