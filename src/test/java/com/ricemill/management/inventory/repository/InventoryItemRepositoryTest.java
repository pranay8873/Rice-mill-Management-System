package com.ricemill.management.inventory.repository;

import com.ricemill.management.inventory.entity.InventoryItem;
import com.ricemill.management.inventory.entity.InventoryTransaction;
import com.ricemill.management.inventory.enums.InventoryCategory;
import com.ricemill.management.inventory.enums.ReferenceType;
import com.ricemill.management.inventory.enums.TransactionType;
import com.ricemill.management.inventory.enums.UnitOfMeasurement;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.jdbc.AutoConfigureTestDatabase;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.test.context.ActiveProfiles;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Persistence tests for inventory items and their movement ledger against the isolated H2 test
 * database, including the uniqueness rules that back the stock operations.
 */
@DataJpaTest
@ActiveProfiles("test")
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
class InventoryItemRepositoryTest {

    @Autowired
    private InventoryItemRepository inventoryItemRepository;

    @Autowired
    private InventoryTransactionRepository inventoryTransactionRepository;

    private InventoryItem headRice;

    @BeforeEach
    void setUp() {
        headRice = inventoryItemRepository.saveAndFlush(
                item("ITM000001", "Head Rice", InventoryCategory.HEAD_RICE,
                        "100.000", "100.000", "1000.000", true));
    }

    @Test
    void savePersistsItemWithTimestamps() {
        assertTrue(headRice.getId() != null);
        assertTrue(headRice.getCreatedAt() != null);
        assertTrue(headRice.getUpdatedAt() != null);
        assertEquals(UnitOfMeasurement.KG, headRice.getUnitOfMeasurement());

        InventoryItem found = inventoryItemRepository.findById(headRice.getId()).orElseThrow();
        assertAmount("100.000", found.getCurrentStock());
        assertAmount("25.00", found.getUnitCost());
    }

    @Test
    void itemCodeIsUnique() {
        InventoryItem duplicate = item("ITM000001", "Another Rice", InventoryCategory.OTHER,
                "0.000", "5.000", "50.000", true);

        assertThrows(DataIntegrityViolationException.class,
                () -> inventoryItemRepository.saveAndFlush(duplicate));
    }

    @Test
    void findByIdAndActiveTrueExcludesDeactivatedItems() {
        InventoryItem inactive = inventoryItemRepository.saveAndFlush(
                item("ITM000002", "Broken Rice", InventoryCategory.BROKEN_RICE,
                        "0.000", "10.000", "500.000", false));

        assertTrue(inventoryItemRepository.findByIdAndActiveTrue(headRice.getId()).isPresent());
        assertFalse(inventoryItemRepository.findByIdAndActiveTrue(inactive.getId()).isPresent());
    }

    @Test
    void lockedFinderReturnsActiveItemsOnly() {
        Optional<InventoryItem> locked =
                inventoryItemRepository.findByIdAndActiveTrueForUpdate(headRice.getId());

        assertTrue(locked.isPresent());
        assertEquals("ITM000001", locked.get().getItemCode());
    }

    @Test
    void findByItemCodeAndExistsByItemCodeWork() {
        assertTrue(inventoryItemRepository.findByItemCode("ITM000001").isPresent());
        assertFalse(inventoryItemRepository.findByItemCode("ITM999999").isPresent());
        assertTrue(inventoryItemRepository.existsByItemCode("ITM000001"));
        assertFalse(inventoryItemRepository.existsByItemCode("ITM999999"));
    }

    @Test
    void existsByItemCodeAndIdNotIgnoresTheItemItself() {
        assertFalse(inventoryItemRepository
                .existsByItemCodeAndIdNot("ITM000001", headRice.getId()));
        assertTrue(inventoryItemRepository.existsByItemCodeAndIdNot("ITM000001", 999L));
    }

    @Test
    void findByActiveTrueReturnsOnlyActiveItems() {
        inventoryItemRepository.saveAndFlush(
                item("ITM000002", "Rice Husk", InventoryCategory.RICE_HUSK,
                        "10.000", "5.000", "500.000", false));

        List<InventoryItem> active = inventoryItemRepository.findByActiveTrue();

        assertEquals(1, active.size());
        assertEquals("ITM000001", active.getFirst().getItemCode());
    }

    @Test
    void findByCategoryReturnsOnlyThatCategory() {
        inventoryItemRepository.saveAndFlush(
                item("ITM000002", "Gunny Bag 50kg", InventoryCategory.GUNNY_BAGS,
                        "500.000", "100.000", "5000.000", true));

        List<InventoryItem> result =
                inventoryItemRepository.findByCategoryAndActiveTrue(InventoryCategory.HEAD_RICE);

        assertEquals(1, result.size());
        assertEquals("Head Rice", result.getFirst().getItemName());
    }

    @Test
    void findByNameMatchesPartialIgnoringCase() {
        List<InventoryItem> result =
                inventoryItemRepository.findByItemNameContainingIgnoreCaseAndActiveTrue("head");

        assertEquals(1, result.size());
        assertEquals(InventoryCategory.HEAD_RICE, result.getFirst().getCategory());

        assertTrue(inventoryItemRepository
                .findByItemNameContainingIgnoreCaseAndActiveTrue("nothing").isEmpty());
    }

    @Test
    void lowStockQueryReturnsItemsAtOrBelowTheirMinimum() {
        // headRice is exactly at its minimum, so it counts as low stock.
        inventoryItemRepository.saveAndFlush(
                item("ITM000002", "Broken Rice", InventoryCategory.BROKEN_RICE,
                        "400.000", "100.000", "1000.000", true));
        inventoryItemRepository.saveAndFlush(
                item("ITM000003", "Rice Bran", InventoryCategory.RICE_BRAN,
                        "0.000", "20.000", "500.000", false));

        List<InventoryItem> lowStock = inventoryItemRepository.findLowStockItems();

        assertEquals(1, lowStock.size());
        assertEquals("ITM000001", lowStock.getFirst().getItemCode());
    }

    @Test
    void findTopByItemCodePrefixReturnsHighestSequence() {
        inventoryItemRepository.saveAndFlush(
                item("ITM000002", "Broken Rice", InventoryCategory.BROKEN_RICE,
                        "0.000", "10.000", "500.000", true));
        inventoryItemRepository.saveAndFlush(
                item("ITM000007", "Rice Bran", InventoryCategory.RICE_BRAN,
                        "0.000", "10.000", "500.000", true));

        Optional<InventoryItem> latest = inventoryItemRepository
                .findTopByItemCodeStartingWithOrderByItemCodeDesc("ITM");

        assertTrue(latest.isPresent());
        assertEquals("ITM000007", latest.get().getItemCode());
    }

    @Test
    void transactionsAreReturnedNewestFirst() {
        inventoryTransactionRepository.saveAndFlush(
                transaction(headRice, TransactionType.STOCK_IN, "50.000",
                        LocalDateTime.of(2026, 2, 1, 9, 0), ReferenceType.MANUAL, null));
        inventoryTransactionRepository.saveAndFlush(
                transaction(headRice, TransactionType.STOCK_OUT, "20.000",
                        LocalDateTime.of(2026, 2, 3, 9, 0), ReferenceType.MANUAL, null));

        List<InventoryTransaction> result = inventoryTransactionRepository
                .findByInventoryItemIdOrderByTransactionDateDescIdDesc(headRice.getId());

        assertEquals(2, result.size());
        assertEquals(TransactionType.STOCK_OUT, result.getFirst().getTransactionType());
        assertEquals("Head Rice", result.getFirst().getInventoryItem().getItemName());
        assertAmount("500.00", result.getFirst().getTotalCost());
    }

    @Test
    void manualMovementsMayRepeatWithNoReferenceDocument() {
        List<InventoryTransaction> saved = List.of(
                inventoryTransactionRepository.saveAndFlush(
                        transaction(headRice, TransactionType.STOCK_IN, "10.000",
                                LocalDateTime.of(2026, 2, 1, 9, 0), ReferenceType.MANUAL, null)),
                inventoryTransactionRepository.saveAndFlush(
                        transaction(headRice, TransactionType.STOCK_IN, "10.000",
                                LocalDateTime.of(2026, 2, 2, 9, 0), ReferenceType.MANUAL, null)));

        assertEquals(2, saved.size());
        assertEquals(2, inventoryTransactionRepository
                .findByInventoryItemIdOrderByTransactionDateDescIdDesc(headRice.getId()).size());
    }

    @Test
    void aMillingBatchCanOnlyBeBookedOncePerItem() {
        inventoryTransactionRepository.saveAndFlush(
                transaction(headRice, TransactionType.STOCK_IN, "600.000",
                        LocalDateTime.of(2026, 2, 10, 9, 0), ReferenceType.MILLING, 7L));

        assertTrue(inventoryTransactionRepository
                .existsByReferenceTypeAndReferenceId(ReferenceType.MILLING, 7L));
        assertTrue(inventoryTransactionRepository
                .existsByReferenceTypeAndReferenceIdAndInventoryItemId(ReferenceType.MILLING, 7L,
                        headRice.getId()));

        InventoryTransaction duplicate = transaction(headRice, TransactionType.STOCK_IN, "600.000",
                LocalDateTime.of(2026, 2, 11, 9, 0), ReferenceType.MILLING, 7L);

        assertThrows(DataIntegrityViolationException.class,
                () -> inventoryTransactionRepository.saveAndFlush(duplicate));
    }

    private InventoryItem item(String code, String name, InventoryCategory category,
                               String currentStock, String minimum, String maximum,
                               boolean active) {
        InventoryItem item = new InventoryItem();
        item.setItemCode(code);
        item.setItemName(name);
        item.setCategory(category);
        item.setUnitOfMeasurement(UnitOfMeasurement.KG);
        item.setCurrentStock(new BigDecimal(currentStock));
        item.setMinimumStockLevel(new BigDecimal(minimum));
        item.setMaximumStockLevel(new BigDecimal(maximum));
        item.setUnitCost(new BigDecimal("25.00"));
        item.setActive(active);
        return item;
    }

    private InventoryTransaction transaction(InventoryItem item, TransactionType type,
                                             String quantity, LocalDateTime date,
                                             ReferenceType referenceType, Long referenceId) {
        InventoryTransaction transaction = new InventoryTransaction();
        transaction.setInventoryItem(item);
        transaction.setTransactionType(type);
        transaction.setQuantity(new BigDecimal(quantity));
        transaction.setUnitCost(new BigDecimal("25.00"));
        transaction.setTotalCost(new BigDecimal(quantity).multiply(new BigDecimal("25.00")));
        transaction.setTransactionDate(date);
        transaction.setReferenceType(referenceType);
        transaction.setReferenceId(referenceId);
        return transaction;
    }

    private void assertAmount(String expected, BigDecimal actual) {
        assertEquals(0, new BigDecimal(expected).compareTo(actual),
                () -> "Expected " + expected + " but was " + actual);
    }
}
