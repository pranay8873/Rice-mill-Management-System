package com.ricemill.management.inventory.service;

import com.ricemill.management.common.exception.DuplicateItemCodeException;
import com.ricemill.management.common.exception.InsufficientStockException;
import com.ricemill.management.common.exception.ResourceNotFoundException;
import com.ricemill.management.config.ModelMapperConfig;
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
import com.ricemill.management.inventory.enums.UnitOfMeasurement;
import com.ricemill.management.inventory.mapper.InventoryItemMapper;
import com.ricemill.management.inventory.mapper.InventoryTransactionMapper;
import com.ricemill.management.inventory.repository.InventoryItemRepository;
import com.ricemill.management.inventory.repository.InventoryTransactionRepository;
import com.ricemill.management.inventory.service.impl.InventoryServiceImpl;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.modelmapper.ModelMapper;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class InventoryServiceImplTest {

    @Mock
    private InventoryItemRepository inventoryItemRepository;

    @Mock
    private InventoryTransactionRepository inventoryTransactionRepository;

    private InventoryService inventoryService;

    @BeforeEach
    void setUp() {
        ModelMapper modelMapper = new ModelMapperConfig().modelMapper();
        inventoryService = new InventoryServiceImpl(
                inventoryItemRepository,
                inventoryTransactionRepository,
                new InventoryItemMapper(modelMapper),
                new InventoryTransactionMapper(modelMapper));
    }

    // --- item creation ---------------------------------------------------------------------

    @Test
    void createGeneratesItemCodeAndStartsEmpty() {
        stubCodeGeneration(Optional.empty());
        stubSave();

        InventoryItemResponseDTO response = inventoryService.createInventoryItem(request(null));

        assertEquals("ITM000001", response.getItemCode());
        assertEquals(0, BigDecimal.ZERO.compareTo(response.getCurrentStock()));
        assertEquals(0, BigDecimal.ZERO.compareTo(response.getStockValue()));
        assertTrue(response.isLowStock());

        // No opening stock, so no movement is recorded.
        verify(inventoryTransactionRepository, never()).save(any(InventoryTransaction.class));
    }

    @Test
    void createContinuesFromTheHighestExistingCode() {
        InventoryItem previous = item();
        previous.setItemCode("ITM000009");
        when(inventoryItemRepository.findTopByItemCodeStartingWithOrderByItemCodeDesc("ITM"))
                .thenReturn(Optional.of(previous));
        when(inventoryItemRepository.existsByItemCode("ITM000010")).thenReturn(false);
        stubSave();

        InventoryItemResponseDTO response = inventoryService.createInventoryItem(request(null));

        assertEquals("ITM000010", response.getItemCode());
    }

    @Test
    void createAcceptsAClientSuppliedCode() {
        when(inventoryItemRepository.existsByItemCode("HR-001")).thenReturn(false);
        stubSave();

        InventoryItemResponseDTO response = inventoryService.createInventoryItem(request(" hr-001 "));

        assertEquals("HR-001", response.getItemCode());
    }

    @Test
    void createRejectsADuplicateItemCode() {
        when(inventoryItemRepository.existsByItemCode("HR-001")).thenReturn(true);

        DuplicateItemCodeException ex = assertThrows(DuplicateItemCodeException.class,
                () -> inventoryService.createInventoryItem(request("HR-001")));

        assertTrue(ex.getMessage().contains("already exists"));
        verify(inventoryItemRepository, never()).save(any(InventoryItem.class));
    }

    @Test
    void createRecordsOpeningStockAsAStockInMovement() {
        stubCodeGeneration(Optional.empty());
        stubSave();

        InventoryItemRequestDTO request = request(null);
        request.setOpeningStock(new BigDecimal("250.000"));

        InventoryItemResponseDTO response = inventoryService.createInventoryItem(request);

        assertEquals(0, new BigDecimal("250.000").compareTo(response.getCurrentStock()));

        ArgumentCaptor<InventoryTransaction> captor =
                ArgumentCaptor.forClass(InventoryTransaction.class);
        verify(inventoryTransactionRepository).save(captor.capture());

        InventoryTransaction transaction = captor.getValue();
        assertEquals(TransactionType.STOCK_IN, transaction.getTransactionType());
        assertEquals(ReferenceType.MANUAL, transaction.getReferenceType());
        assertEquals(0, new BigDecimal("250.000").compareTo(transaction.getQuantity()));
        assertEquals("Opening stock", transaction.getNotes());
    }

    @Test
    void createRejectsAMaximumBelowTheMinimumLevel() {
        when(inventoryItemRepository.existsByItemCode("HR-001")).thenReturn(false);

        InventoryItemRequestDTO request = request("HR-001");
        request.setMaximumStockLevel(new BigDecimal("50.000"));

        IllegalArgumentException ex = assertThrows(IllegalArgumentException.class,
                () -> inventoryService.createInventoryItem(request));

        assertTrue(ex.getMessage().contains("must not be less than minimum stock level"));
        verify(inventoryItemRepository, never()).save(any(InventoryItem.class));
    }

    // --- reads and updates -----------------------------------------------------------------

    @Test
    void getByIdReturnsTheItem() {
        when(inventoryItemRepository.findByIdAndActiveTrue(1L)).thenReturn(Optional.of(item()));

        assertEquals("ITM000001", inventoryService.getInventoryItemById(1L).getItemCode());
    }

    @Test
    void missingItemIsReported() {
        when(inventoryItemRepository.findByIdAndActiveTrue(99L)).thenReturn(Optional.empty());

        ResourceNotFoundException ex = assertThrows(ResourceNotFoundException.class,
                () -> inventoryService.getInventoryItemById(99L));

        assertTrue(ex.getMessage().contains("InventoryItem not found"));
    }

    @Test
    void updateKeepsStockUntouched() {
        InventoryItem existing = item();
        when(inventoryItemRepository.findByIdAndActiveTrue(1L)).thenReturn(Optional.of(existing));
        when(inventoryItemRepository.saveAndFlush(any(InventoryItem.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        InventoryItemRequestDTO request = request(null);
        request.setItemName("Broken Rice");

        InventoryItemResponseDTO response = inventoryService.updateInventoryItem(1L, request);

        assertEquals("Broken Rice", response.getItemName());
        assertEquals("ITM000001", response.getItemCode());
        assertEquals(0, new BigDecimal("100.000").compareTo(response.getCurrentStock()));
    }

    @Test
    void updateRejectsACodeOwnedByAnotherItem() {
        when(inventoryItemRepository.findByIdAndActiveTrue(1L)).thenReturn(Optional.of(item()));
        when(inventoryItemRepository.existsByItemCodeAndIdNot("HR-001", 1L)).thenReturn(true);

        assertThrows(DuplicateItemCodeException.class,
                () -> inventoryService.updateInventoryItem(1L, request("HR-001")));
    }

    @Test
    void deactivateSoftDeletesTheItem() {
        InventoryItem existing = item();
        when(inventoryItemRepository.findByIdAndActiveTrue(1L)).thenReturn(Optional.of(existing));
        when(inventoryItemRepository.saveAndFlush(any(InventoryItem.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        inventoryService.deactivateInventoryItem(1L);

        assertFalse(existing.getActive());
        verify(inventoryItemRepository, never()).delete(any(InventoryItem.class));
        verify(inventoryItemRepository, never()).deleteById(any(Long.class));
    }

    // --- stock in --------------------------------------------------------------------------

    @Test
    void addStockIncreasesStockAndWritesATransaction() {
        stubLockedItem();
        stubStockSave();

        StockUpdateResponseDTO result = inventoryService.addStock(1L, stockOperation("50.000", null));

        assertEquals(0, new BigDecimal("100.000").compareTo(result.getPreviousStock()));
        assertEquals(0, new BigDecimal("150.000").compareTo(result.getItem().getCurrentStock()));

        InventoryTransactionResponseDTO transaction = result.getTransaction();
        assertEquals(TransactionType.STOCK_IN, transaction.getTransactionType());
        assertEquals(ReferenceType.MANUAL, transaction.getReferenceType());
        assertEquals(0, new BigDecimal("50.000").compareTo(transaction.getQuantity()));
        // Falls back to the item's unit cost of 25.00.
        assertEquals(0, new BigDecimal("25.00").compareTo(transaction.getUnitCost()));
        assertEquals(0, new BigDecimal("1250.00").compareTo(transaction.getTotalCost()));
    }

    @Test
    void addStockUsesTheSuppliedUnitCostAndReference() {
        stubLockedItem();
        stubStockSave();

        StockOperationRequestDTO request = stockOperation("10.000", "30.00");
        request.setReferenceType(ReferenceType.PURCHASE);
        request.setReferenceId(55L);

        StockUpdateResponseDTO result = inventoryService.addStock(1L, request);

        InventoryTransactionResponseDTO transaction = result.getTransaction();
        assertEquals(0, new BigDecimal("30.00").compareTo(transaction.getUnitCost()));
        assertEquals(0, new BigDecimal("300.00").compareTo(transaction.getTotalCost()));
        assertEquals(ReferenceType.PURCHASE, transaction.getReferenceType());
        assertEquals(55L, transaction.getReferenceId());
    }

    @Test
    void addStockCannotExceedTheMaximumStockLevel() {
        InventoryItem existing = item();
        existing.setMaximumStockLevel(new BigDecimal("120.000"));
        when(inventoryItemRepository.findByIdAndActiveTrueForUpdate(1L)).thenReturn(Optional.of(existing));

        IllegalArgumentException ex = assertThrows(IllegalArgumentException.class,
                () -> inventoryService.addStock(1L, stockOperation("50.000", null)));

        assertTrue(ex.getMessage().contains("above the maximum stock level"));
        assertEquals(0, new BigDecimal("100.000").compareTo(existing.getCurrentStock()));
        verify(inventoryTransactionRepository, never()).save(any(InventoryTransaction.class));
    }

    @Test
    void addStockRequiresAPositiveQuantity() {
        stubLockedItem();

        IllegalArgumentException ex = assertThrows(IllegalArgumentException.class,
                () -> inventoryService.addStock(1L, stockOperation("0.000", null)));

        assertEquals("Quantity must be greater than zero", ex.getMessage());
        verify(inventoryItemRepository, never()).saveAndFlush(any(InventoryItem.class));
    }

    @Test
    void stockOperationsRequireAnActiveItem() {
        when(inventoryItemRepository.findByIdAndActiveTrueForUpdate(9L)).thenReturn(Optional.empty());

        assertThrows(ResourceNotFoundException.class,
                () -> inventoryService.addStock(9L, stockOperation("10.000", null)));
    }

    // --- stock out -------------------------------------------------------------------------

    @Test
    void reduceStockDecreasesStock() {
        stubLockedItem();
        stubStockSave();

        StockUpdateResponseDTO result =
                inventoryService.reduceStock(1L, stockOperation("40.000", null));

        assertEquals(0, new BigDecimal("60.000").compareTo(result.getItem().getCurrentStock()));
        assertEquals(TransactionType.STOCK_OUT, result.getTransaction().getTransactionType());
    }

    @Test
    void reduceStockCanEmptyTheItem() {
        stubLockedItem();
        stubStockSave();

        StockUpdateResponseDTO result =
                inventoryService.reduceStock(1L, stockOperation("100.000", null));

        assertEquals(0, BigDecimal.ZERO.compareTo(result.getItem().getCurrentStock()));
    }

    @Test
    void reduceStockBelowZeroIsRejected() {
        stubLockedItem();

        InsufficientStockException ex = assertThrows(InsufficientStockException.class,
                () -> inventoryService.reduceStock(1L, stockOperation("150.000", null)));

        assertTrue(ex.getMessage().contains("Insufficient stock"));
        verify(inventoryItemRepository, never()).saveAndFlush(any(InventoryItem.class));
        verify(inventoryTransactionRepository, never()).save(any(InventoryTransaction.class));
    }

    // --- adjustments -----------------------------------------------------------------------

    @Test
    void adjustmentUpwardsRecordsTheDifference() {
        stubLockedItem();
        stubStockSave();

        StockUpdateResponseDTO result = inventoryService.adjustStock(1L, adjustment("175.000"));

        assertEquals(0, new BigDecimal("100.000").compareTo(result.getPreviousStock()));
        assertEquals(0, new BigDecimal("175.000").compareTo(result.getItem().getCurrentStock()));

        InventoryTransactionResponseDTO transaction = result.getTransaction();
        assertEquals(TransactionType.ADJUSTMENT, transaction.getTransactionType());
        assertEquals(ReferenceType.ADJUSTMENT, transaction.getReferenceType());
        assertEquals(0, new BigDecimal("75.000").compareTo(transaction.getQuantity()));
        assertEquals("Physical count", transaction.getNotes());
    }

    @Test
    void adjustmentDownwardsRecordsTheDifference() {
        stubLockedItem();
        stubStockSave();

        StockUpdateResponseDTO result = inventoryService.adjustStock(1L, adjustment("90.000"));

        assertEquals(0, new BigDecimal("90.000").compareTo(result.getItem().getCurrentStock()));
        assertEquals(0, new BigDecimal("10.000").compareTo(result.getTransaction().getQuantity()));
    }

    @Test
    void adjustmentToTheSameQuantityIsRejected() {
        stubLockedItem();

        IllegalArgumentException ex = assertThrows(IllegalArgumentException.class,
                () -> inventoryService.adjustStock(1L, adjustment("100.000")));

        assertTrue(ex.getMessage().contains("nothing to adjust"));
        verify(inventoryTransactionRepository, never()).save(any(InventoryTransaction.class));
    }

    // --- queries ---------------------------------------------------------------------------

    @Test
    void currentStockIsReturnedForAnActiveItem() {
        when(inventoryItemRepository.findByIdAndActiveTrue(1L)).thenReturn(Optional.of(item()));

        InventoryItemResponseDTO response = inventoryService.getCurrentStock(1L);

        assertEquals(0, new BigDecimal("100.000").compareTo(response.getCurrentStock()));
        assertEquals(0, new BigDecimal("2500.00").compareTo(response.getStockValue()));
    }

    @Test
    void lowStockItemsAreReturned() {
        when(inventoryItemRepository.findLowStockItems()).thenReturn(List.of(item()));

        assertEquals(1, inventoryService.getLowStockItems().size());
    }

    @Test
    void searchTrimsTheNameAndRejectsBlankInput() {
        when(inventoryItemRepository.findByItemNameContainingIgnoreCaseAndActiveTrue("Rice"))
                .thenReturn(List.of(item()));

        assertEquals(1, inventoryService.searchItemsByName(" Rice ").size());

        IllegalArgumentException ex = assertThrows(IllegalArgumentException.class,
                () -> inventoryService.searchItemsByName(" "));
        assertEquals("Search item name must not be blank", ex.getMessage());
    }

    @Test
    void itemsCanBeListedByCategory() {
        when(inventoryItemRepository.findByCategoryAndActiveTrue(InventoryCategory.HEAD_RICE))
                .thenReturn(List.of(item()));

        assertEquals(1, inventoryService.getItemsByCategory(InventoryCategory.HEAD_RICE).size());

        IllegalArgumentException ex = assertThrows(IllegalArgumentException.class,
                () -> inventoryService.getItemsByCategory(null));
        assertEquals("Category is required", ex.getMessage());
    }

    @Test
    void transactionHistoryIsReturnedForAnItem() {
        InventoryTransaction transaction = new InventoryTransaction();
        transaction.setId(5L);
        transaction.setInventoryItem(item());
        transaction.setTransactionType(TransactionType.STOCK_IN);
        transaction.setQuantity(new BigDecimal("10.000"));
        transaction.setUnitCost(new BigDecimal("25.00"));
        transaction.setTotalCost(new BigDecimal("250.00"));
        transaction.setTransactionDate(LocalDateTime.of(2026, 2, 10, 9, 0));
        transaction.setReferenceType(ReferenceType.MANUAL);

        when(inventoryItemRepository.existsById(1L)).thenReturn(true);
        when(inventoryTransactionRepository.findByInventoryItemIdOrderByTransactionDateDescIdDesc(1L))
                .thenReturn(List.of(transaction));

        List<InventoryTransactionResponseDTO> result = inventoryService.getTransactionsByItemId(1L);

        assertEquals(1, result.size());
        assertEquals("ITM000001", result.getFirst().getItemCode());
        assertEquals(TransactionType.STOCK_IN, result.getFirst().getTransactionType());
    }

    @Test
    void transactionHistoryForUnknownItemIsReported() {
        when(inventoryItemRepository.existsById(99L)).thenReturn(false);

        ResourceNotFoundException ex = assertThrows(ResourceNotFoundException.class,
                () -> inventoryService.getTransactionsByItemId(99L));

        assertTrue(ex.getMessage().contains("InventoryItem not found"));
    }

    // --- helpers ---------------------------------------------------------------------------

    private void stubSave() {
        lenient().when(inventoryItemRepository.save(any(InventoryItem.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));
        lenient().when(inventoryItemRepository.saveAndFlush(any(InventoryItem.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));
        lenient().when(inventoryTransactionRepository.save(any(InventoryTransaction.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));
    }

    private void stubCodeGeneration(Optional<InventoryItem> latest) {
        lenient().when(inventoryItemRepository.findTopByItemCodeStartingWithOrderByItemCodeDesc("ITM"))
                .thenReturn(latest);
        lenient().when(inventoryItemRepository.existsByItemCode(anyString())).thenReturn(false);
    }

    private void stubLockedItem() {
        when(inventoryItemRepository.findByIdAndActiveTrueForUpdate(1L))
                .thenReturn(Optional.of(item()));
    }

    private void stubStockSave() {
        lenient().when(inventoryItemRepository.saveAndFlush(any(InventoryItem.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));
        lenient().when(inventoryTransactionRepository.save(any(InventoryTransaction.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));
    }

    private InventoryItemRequestDTO request(String itemCode) {
        InventoryItemRequestDTO request = new InventoryItemRequestDTO();
        request.setItemCode(itemCode);
        request.setItemName("Head Rice");
        request.setCategory(InventoryCategory.HEAD_RICE);
        request.setUnitOfMeasurement(UnitOfMeasurement.KG);
        request.setMinimumStockLevel(new BigDecimal("100.000"));
        request.setMaximumStockLevel(new BigDecimal("1000.000"));
        request.setUnitCost(new BigDecimal("25.00"));
        return request;
    }

    private StockOperationRequestDTO stockOperation(String quantity, String unitCost) {
        StockOperationRequestDTO request = new StockOperationRequestDTO();
        request.setQuantity(new BigDecimal(quantity));
        request.setUnitCost(unitCost == null ? null : new BigDecimal(unitCost));
        request.setNotes("Goods received");
        return request;
    }

    private StockAdjustmentRequestDTO adjustment(String newQuantity) {
        StockAdjustmentRequestDTO request = new StockAdjustmentRequestDTO();
        request.setNewQuantity(new BigDecimal(newQuantity));
        request.setReason("Physical count");
        return request;
    }

    private InventoryItem item() {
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
