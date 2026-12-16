package com.ricemill.management.inventory.service;

import com.ricemill.management.common.exception.ResourceNotFoundException;
import com.ricemill.management.config.ModelMapperConfig;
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
import com.ricemill.management.inventory.service.impl.MillingInventoryServiceImpl;
import com.ricemill.management.milling.entity.MillingBatch;
import com.ricemill.management.milling.repository.MillingBatchRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.modelmapper.ModelMapper;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class MillingInventoryServiceImplTest {

    @Mock
    private MillingBatchRepository millingBatchRepository;

    @Mock
    private InventoryItemRepository inventoryItemRepository;

    @Mock
    private InventoryTransactionRepository inventoryTransactionRepository;

    private MillingInventoryService millingInventoryService;

    @BeforeEach
    void setUp() {
        ModelMapper modelMapper = new ModelMapperConfig().modelMapper();
        millingInventoryService = new MillingInventoryServiceImpl(
                millingBatchRepository,
                inventoryItemRepository,
                inventoryTransactionRepository,
                new InventoryTransactionMapper(modelMapper));
    }

    @Test
    void postsAllFourOutputsIntoTheirCategoryItems() {
        stubBatch(true);
        stubDestinationItems(UnitOfMeasurement.KG);
        stubSaves();

        MillingBatchInventoryResponseDTO response = millingInventoryService.postMillingBatchOutput(7L);

        assertFalse(response.isAlreadyPosted());
        assertEquals(7L, response.getMillingBatchId());
        assertEquals("MILL-2026-0001", response.getBatchCode());
        assertEquals(4, response.getItemsPosted());
        assertEquals(4, response.getTransactions().size());

        List<InventoryTransaction> saved = captureTransactions(4);
        assertQuantities(saved, "600.000", "150.000", "100.000", "100.000");

        for (InventoryTransaction transaction : saved) {
            assertEquals(TransactionType.STOCK_IN, transaction.getTransactionType());
            assertEquals(ReferenceType.MILLING, transaction.getReferenceType());
            assertEquals(7L, transaction.getReferenceId());
        }
    }

    @Test
    void stockOfEachDestinationItemIsIncreasedByItsOutput() {
        stubBatch(true);
        stubDestinationItems(UnitOfMeasurement.KG);
        stubSaves();

        millingInventoryService.postMillingBatchOutput(7L);

        List<InventoryItem> items = captureSavedItems();
        assertStockQuantities(items.stream().map(InventoryItem::getCurrentStock).toList(),
                "600.000", "150.000", "100.000", "100.000");
    }

    @Test
    void zeroOutputIsSkipped() {
        MillingBatch batch = batch(true);
        batch.setHuskWeight(BigDecimal.ZERO);
        when(millingBatchRepository.findByIdAndActiveTrue(7L)).thenReturn(Optional.of(batch));
        stubDestinationItems(UnitOfMeasurement.KG);
        stubSaves();

        MillingBatchInventoryResponseDTO response = millingInventoryService.postMillingBatchOutput(7L);

        assertEquals(3, response.getItemsPosted());
        assertEquals(3, captureTransactions(3).size());
    }

    @Test
    void quintalItemsReceiveTheOutputConvertedFromKilograms() {
        stubBatch(true);
        stubDestinationItems(UnitOfMeasurement.QUINTAL);
        stubSaves();

        millingInventoryService.postMillingBatchOutput(7L);

        List<InventoryTransaction> saved = captureTransactions(4);
        // 600 kg of head rice is 6 quintals.
        assertQuantities(saved, "6.000", "1.500", "1.000", "1.000");
    }

    @Test
    void anItemCountedInBagsCannotReceiveWeight() {
        stubBatch(true);
        stubDestinationItems(UnitOfMeasurement.BAG);

        IllegalArgumentException ex = assertThrows(IllegalArgumentException.class,
                () -> millingInventoryService.postMillingBatchOutput(7L));

        assertTrue(ex.getMessage().contains("can only be posted to a KG or QUINTAL item"));
        verify(inventoryTransactionRepository, never()).save(any(InventoryTransaction.class));
    }

    @Test
    void aBatchIsNeverPostedTwice() {
        stubBatch(true);
        when(inventoryTransactionRepository.existsByReferenceTypeAndReferenceId(ReferenceType.MILLING, 7L))
                .thenReturn(true);
        when(inventoryTransactionRepository
                .findByReferenceTypeAndReferenceIdOrderByIdAsc(ReferenceType.MILLING, 7L))
                .thenReturn(List.of());

        MillingBatchInventoryResponseDTO response = millingInventoryService.postMillingBatchOutput(7L);

        assertTrue(response.isAlreadyPosted());
        assertEquals(0, response.getItemsPosted());
        verify(inventoryItemRepository, never()).findActiveByCategoryForUpdate(any());
        verify(inventoryItemRepository, never()).saveAndFlush(any(InventoryItem.class));
        verify(inventoryTransactionRepository, never()).save(any(InventoryTransaction.class));
    }

    @Test
    void aMissingDestinationItemIsReported() {
        stubBatch(true);
        when(inventoryItemRepository.findActiveByCategoryForUpdate(InventoryCategory.HEAD_RICE))
                .thenReturn(List.of());

        ResourceNotFoundException ex = assertThrows(ResourceNotFoundException.class,
                () -> millingInventoryService.postMillingBatchOutput(7L));

        assertTrue(ex.getMessage().contains("No active inventory item is configured"));
    }

    @Test
    void unknownBatchIsReported() {
        when(millingBatchRepository.findByIdAndActiveTrue(7L)).thenReturn(Optional.empty());

        ResourceNotFoundException ex = assertThrows(ResourceNotFoundException.class,
                () -> millingInventoryService.postMillingBatchOutput(7L));

        assertTrue(ex.getMessage().contains("MillingBatch not found"));
    }

    private void stubBatch(boolean active) {
        MillingBatch batch = batch(active);
        when(millingBatchRepository.findByIdAndActiveTrue(7L)).thenReturn(Optional.of(batch));
        when(inventoryTransactionRepository
                .existsByReferenceTypeAndReferenceId(ReferenceType.MILLING, 7L))
                .thenReturn(false);
    }

    private void stubDestinationItems(UnitOfMeasurement unit) {
        when(inventoryItemRepository.findActiveByCategoryForUpdate(any(InventoryCategory.class)))
                .thenAnswer(invocation -> List.of(item(invocation.getArgument(0), unit)));
    }

    private void stubSaves() {
        when(inventoryItemRepository.saveAndFlush(any(InventoryItem.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));
        when(inventoryTransactionRepository.save(any(InventoryTransaction.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));
    }

    private List<InventoryTransaction> captureTransactions(int expected) {
        ArgumentCaptor<InventoryTransaction> captor =
                ArgumentCaptor.forClass(InventoryTransaction.class);
        verify(inventoryTransactionRepository, org.mockito.Mockito.times(expected)).save(captor.capture());
        return captor.getAllValues();
    }

    private List<InventoryItem> captureSavedItems() {
        ArgumentCaptor<InventoryItem> captor = ArgumentCaptor.forClass(InventoryItem.class);
        verify(inventoryItemRepository, org.mockito.Mockito.times(4)).saveAndFlush(captor.capture());
        return new ArrayList<>(captor.getAllValues());
    }

    private void assertQuantities(List<InventoryTransaction> transactions, String... expected) {
        assertEquals(expected.length, transactions.size());
        for (int i = 0; i < expected.length; i++) {
            BigDecimal actual = transactions.get(i).getQuantity();
            String wanted = expected[i];
            assertEquals(0, new BigDecimal(wanted).compareTo(actual),
                    () -> "Expected " + wanted + " but was " + actual);
        }
    }

    private void assertStockQuantities(List<BigDecimal> actual, String... expected) {
        assertEquals(expected.length, actual.size());
        for (int i = 0; i < expected.length; i++) {
            BigDecimal quantity = actual.get(i);
            String wanted = expected[i];
            assertEquals(0, new BigDecimal(wanted).compareTo(quantity),
                    () -> "Expected " + wanted + " but was " + quantity);
        }
    }

    private MillingBatch batch(boolean active) {
        MillingBatch batch = new MillingBatch();
        batch.setId(7L);
        batch.setBatchCode("MILL-2026-0001");
        batch.setHeadRiceWeight(new BigDecimal("600.000"));
        batch.setBrokenRiceWeight(new BigDecimal("150.000"));
        batch.setBranWeight(new BigDecimal("100.000"));
        batch.setHuskWeight(new BigDecimal("100.000"));
        batch.setActive(active);
        return batch;
    }

    private InventoryItem item(InventoryCategory category, UnitOfMeasurement unit) {
        InventoryItem item = new InventoryItem();
        item.setId((long) (category.ordinal() + 1));
        item.setItemCode("ITM-" + category.name());
        item.setItemName(category.name());
        item.setCategory(category);
        item.setUnitOfMeasurement(unit);
        item.setCurrentStock(BigDecimal.ZERO);
        item.setMinimumStockLevel(new BigDecimal("10.000"));
        item.setMaximumStockLevel(new BigDecimal("10000.000"));
        item.setUnitCost(new BigDecimal("25.00"));
        item.setActive(true);
        return item;
    }
}
