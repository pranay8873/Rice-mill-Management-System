package com.ricemill.management.inventory.mapper;

import com.ricemill.management.config.ModelMapperConfig;
import com.ricemill.management.inventory.dto.request.InventoryItemRequestDTO;
import com.ricemill.management.inventory.dto.response.InventoryItemResponseDTO;
import com.ricemill.management.inventory.entity.InventoryItem;
import com.ricemill.management.inventory.enums.InventoryCategory;
import com.ricemill.management.inventory.enums.UnitOfMeasurement;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.modelmapper.ModelMapper;

import java.math.BigDecimal;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class InventoryItemMapperTest {

    private InventoryItemMapper mapper;

    @BeforeEach
    void setUp() {
        ModelMapper modelMapper = new ModelMapperConfig().modelMapper();
        mapper = new InventoryItemMapper(modelMapper);
    }

    @Test
    void toEntityCopiesMasterDataAndNormalisesTheCode() {
        InventoryItemRequestDTO request = request(" itm-01 ");

        InventoryItem item = mapper.toEntity(request);

        assertEquals("ITM-01", item.getItemCode());
        assertEquals("Head Rice", item.getItemName());
        assertEquals(InventoryCategory.HEAD_RICE, item.getCategory());
        assertEquals(UnitOfMeasurement.KG, item.getUnitOfMeasurement());
        assertEquals(0, new BigDecimal("10.000").compareTo(item.getMinimumStockLevel()));
        assertEquals(0, new BigDecimal("1000.000").compareTo(item.getMaximumStockLevel()));
        assertEquals(0, new BigDecimal("25.00").compareTo(item.getUnitCost()));
        assertTrue(item.getActive());
    }

    @Test
    void toEntityNeverTakesStockFromTheRequest() {
        InventoryItemRequestDTO request = request(null);
        request.setOpeningStock(new BigDecimal("250.000"));

        InventoryItem item = mapper.toEntity(request);

        // Opening stock is booked as a transaction by the service, not assigned here.
        assertEquals(0, BigDecimal.ZERO.compareTo(item.getCurrentStock()));
        assertNull(item.getItemCode());
    }

    @Test
    void updateEntityKeepsStockAndExistingCodeWhenCodeIsOmitted() {
        InventoryItem item = existingItem();

        mapper.updateEntity(request(null), item);

        assertEquals("ITM000001", item.getItemCode());
        assertEquals(0, new BigDecimal("100.000").compareTo(item.getCurrentStock()));
        assertEquals("Head Rice", item.getItemName());
    }

    @Test
    void updateEntityRenamesTheCodeWhenOneIsSupplied() {
        InventoryItem item = existingItem();

        mapper.updateEntity(request("itm-77"), item);

        assertEquals("ITM-77", item.getItemCode());
        assertEquals(0, new BigDecimal("100.000").compareTo(item.getCurrentStock()));
    }

    @Test
    void toResponseAddsStockValueAndLowStockFlag() {
        InventoryItem item = existingItem();

        InventoryItemResponseDTO response = mapper.toResponse(item);

        assertEquals("ITM000001", response.getItemCode());
        assertEquals(0, new BigDecimal("2500.00").compareTo(response.getStockValue()));
        assertTrue(response.isLowStock());

        item.setCurrentStock(new BigDecimal("200.000"));
        assertFalse(mapper.toResponse(item).isLowStock());
    }

    private InventoryItemRequestDTO request(String itemCode) {
        InventoryItemRequestDTO request = new InventoryItemRequestDTO();
        request.setItemCode(itemCode);
        request.setItemName("Head Rice");
        request.setCategory(InventoryCategory.HEAD_RICE);
        request.setUnitOfMeasurement(UnitOfMeasurement.KG);
        request.setMinimumStockLevel(new BigDecimal("10.000"));
        request.setMaximumStockLevel(new BigDecimal("1000.000"));
        request.setUnitCost(new BigDecimal("25.00"));
        return request;
    }

    private InventoryItem existingItem() {
        InventoryItem item = new InventoryItem();
        item.setId(1L);
        item.setItemCode("ITM000001");
        item.setItemName("Head Rice");
        item.setCategory(InventoryCategory.HEAD_RICE);
        item.setUnitOfMeasurement(UnitOfMeasurement.KG);
        item.setCurrentStock(new BigDecimal("100.000"));
        item.setMinimumStockLevel(new BigDecimal("100.000"));
        item.setMaximumStockLevel(new BigDecimal("1000.000"));
        item.setUnitCost(new BigDecimal("25.00"));
        item.setActive(true);
        return item;
    }
}
