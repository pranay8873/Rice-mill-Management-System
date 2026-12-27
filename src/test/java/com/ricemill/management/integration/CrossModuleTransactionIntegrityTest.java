package com.ricemill.management.integration;

import com.ricemill.management.accounting.entity.Account;
import com.ricemill.management.accounting.entity.JournalEntry;
import com.ricemill.management.accounting.entity.JournalEntryLine;
import com.ricemill.management.accounting.enums.AccountType;
import com.ricemill.management.accounting.enums.TransactionType;
import com.ricemill.management.accounting.repository.AccountRepository;
import com.ricemill.management.accounting.repository.JournalEntryRepository;
import com.ricemill.management.accounting.service.JournalEntryService;
import com.ricemill.management.common.exception.InsufficientStockException;
import com.ricemill.management.common.exception.ResourceNotFoundException;
import com.ricemill.management.customer.dto.request.CustomerRequestDTO;
import com.ricemill.management.customer.dto.response.CustomerResponseDTO;
import com.ricemill.management.customer.enums.CustomerType;
import com.ricemill.management.customer.repository.CustomerRepository;
import com.ricemill.management.customer.service.CustomerService;
import com.ricemill.management.farmer.dto.request.FarmerRequestDTO;
import com.ricemill.management.farmer.dto.response.FarmerResponseDTO;
import com.ricemill.management.farmer.repository.FarmerRepository;
import com.ricemill.management.farmer.service.FarmerService;
import com.ricemill.management.inventory.dto.request.InventoryItemRequestDTO;
import com.ricemill.management.inventory.dto.request.StockAdjustmentRequestDTO;
import com.ricemill.management.inventory.dto.request.StockOperationRequestDTO;
import com.ricemill.management.inventory.dto.response.InventoryItemResponseDTO;
import com.ricemill.management.inventory.dto.response.MillingBatchInventoryResponseDTO;
import com.ricemill.management.inventory.enums.InventoryCategory;
import com.ricemill.management.inventory.enums.ReferenceType;
import com.ricemill.management.inventory.enums.UnitOfMeasurement;
import com.ricemill.management.inventory.repository.InventoryItemRepository;
import com.ricemill.management.inventory.repository.InventoryTransactionRepository;
import com.ricemill.management.inventory.service.InventoryService;
import com.ricemill.management.inventory.service.MillingInventoryService;
import com.ricemill.management.milling.dto.request.MillingBatchRequestDTO;
import com.ricemill.management.milling.dto.response.MillingBatchResponseDTO;
import com.ricemill.management.milling.enums.MillingType;
import com.ricemill.management.milling.repository.MillingBatchRepository;
import com.ricemill.management.milling.service.MillingBatchService;
import com.ricemill.management.procurement.dto.request.ProcurementRequestDTO;
import com.ricemill.management.procurement.dto.response.ProcurementResponseDTO;
import com.ricemill.management.procurement.repository.ProcurementRepository;
import com.ricemill.management.procurement.service.ProcurementService;
import com.ricemill.management.sales.dto.request.SalesOrderItemRequestDTO;
import com.ricemill.management.sales.dto.request.SalesOrderRequestDTO;
import com.ricemill.management.sales.dto.response.SalesOrderResponseDTO;
import com.ricemill.management.sales.enums.SalesOrderStatus;
import com.ricemill.management.sales.repository.SalesOrderRepository;
import com.ricemill.management.sales.repository.SalesPaymentRepository;
import com.ricemill.management.sales.service.SalesService;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Real-transaction integrity tests (NO class-level @Transactional) so Spring's test harness
 * does not mask missing rollbacks, partial commits, or duplicate side effects.
 */
@SpringBootTest
@ActiveProfiles("test")
class CrossModuleTransactionIntegrityTest {

    @Autowired private FarmerService farmerService;
    @Autowired private ProcurementService procurementService;
    @Autowired private MillingBatchService millingBatchService;
    @Autowired private InventoryService inventoryService;
    @Autowired private MillingInventoryService millingInventoryService;
    @Autowired private CustomerService customerService;
    @Autowired private SalesService salesService;
    @Autowired private JournalEntryService journalEntryService;
    @Autowired private AccountRepository accountRepository;
    @Autowired private JournalEntryRepository journalEntryRepository;
    @Autowired private InventoryItemRepository inventoryItemRepository;
    @Autowired private InventoryTransactionRepository inventoryTransactionRepository;
    @Autowired private SalesOrderRepository salesOrderRepository;
    @Autowired private SalesPaymentRepository salesPaymentRepository;
    @Autowired private MillingBatchRepository millingBatchRepository;
    @Autowired private ProcurementRepository procurementRepository;
    @Autowired private CustomerRepository customerRepository;
    @Autowired private FarmerRepository farmerRepository;

    private final List<Long> createdAccountIds = new ArrayList<>();

    @BeforeEach
    void resetDatabase() {
        createdAccountIds.clear();
        cleanTestTables();

        ensureAccount("INV-001", "Inventory", AccountType.ASSET);
        ensureAccount("AP-001", "Accounts Payable", AccountType.LIABILITY);
        ensureAccount("CASH-001", "Cash on Hand", AccountType.ASSET);
        ensureAccount("AR-001", "Accounts Receivable", AccountType.ASSET);
        ensureAccount("REV-001", "Sales Revenue", AccountType.INCOME);
        ensureAccount("ADV-001", "Customer Advances", AccountType.LIABILITY);
        resetAccountBalances();
    }

    @AfterEach
    void cleanupAfterTest() {
        cleanTestTables();
        for (Long accountId : createdAccountIds) {
            accountRepository.deleteById(accountId);
        }
        createdAccountIds.clear();
        resetAccountBalances();
    }

    private void cleanTestTables() {
        inventoryTransactionRepository.deleteAll();
        salesPaymentRepository.deleteAll();
        salesOrderRepository.deleteAll();
        millingBatchRepository.deleteAll();
        procurementRepository.deleteAll();
        inventoryItemRepository.deleteAll();
        journalEntryRepository.deleteAll();
        customerRepository.deleteAll();
        farmerRepository.deleteAll();
    }

    private void resetAccountBalances() {
        accountRepository.findAll().forEach(account -> {
            account.setOpeningBalance(BigDecimal.ZERO);
            account.setCurrentBalance(BigDecimal.ZERO);
            accountRepository.saveAndFlush(account);
        });
    }

    private Account ensureAccount(String code, String name, AccountType type) {
        return accountRepository.findByAccountCode(code).orElseGet(() -> {
            Account a = new Account();
            a.setAccountCode(code);
            a.setAccountName(name);
            a.setAccountType(type);
            a.setOpeningBalance(BigDecimal.ZERO);
            a.setCurrentBalance(BigDecimal.ZERO);
            a.setIsActive(true);
            Account saved = accountRepository.saveAndFlush(a);
            createdAccountIds.add(saved.getId());
            return saved;
        });
    }

    private String uniquePhone() {
        String digits = String.valueOf(Math.abs(UUID.randomUUID().getLeastSignificantBits()));
        return "9" + digits.substring(0, 9);
    }

    @Test
    void salesConfirmRollback_secondItemInsufficient_rollsBackFirstItemStockAndLedger() {
        CustomerResponseDTO customer = customerService.createCustomer(new CustomerRequestDTO(
                "Tx Customer 1", CustomerType.WHOLESALE, uniquePhone(), null, null,
                "Road 1", "Hyd", "TS", "500001", null, new BigDecimal("100000.00"), null));

        InventoryItemResponseDTO item1 = inventoryService.createInventoryItem(new InventoryItemRequestDTO(
                "TX-R1", "Tx Rice 1", InventoryCategory.HEAD_RICE, UnitOfMeasurement.KG,
                new BigDecimal("100.000"), BigDecimal.ZERO, new BigDecimal("500.000"),
                new BigDecimal("40.00"), "MILL_OWNED"));
        InventoryItemResponseDTO item2 = inventoryService.createInventoryItem(new InventoryItemRequestDTO(
                "TX-R2", "Tx Rice 2", InventoryCategory.BROKEN_RICE, UnitOfMeasurement.KG,
                new BigDecimal("5.000"), BigDecimal.ZERO, new BigDecimal("500.000"),
                new BigDecimal("25.00"), "MILL_OWNED"));

        SalesOrderResponseDTO draft = salesService.createOrder(new SalesOrderRequestDTO(
                customer.getId(), LocalDate.now(), null, BigDecimal.ZERO, "Two-line rollback test",
                List.of(
                        new SalesOrderItemRequestDTO(item1.getId(), new BigDecimal("20.000"), new BigDecimal("60.00"), BigDecimal.ZERO, BigDecimal.ZERO),
                        new SalesOrderItemRequestDTO(item2.getId(), new BigDecimal("50.000"), new BigDecimal("35.00"), BigDecimal.ZERO, BigDecimal.ZERO)
                )));

        assertThrows(InsufficientStockException.class, () -> salesService.confirmOrder(draft.getId()));

        // Verify committed state: item1 MUST still be 100.000, zero SALE txns, zero JEs, order still DRAFT, AR still 0
        assertEquals(0, new BigDecimal("100.000").compareTo(inventoryService.getInventoryItemById(item1.getId()).getCurrentStock()));
        assertEquals(0, new BigDecimal("5.000").compareTo(inventoryService.getInventoryItemById(item2.getId()).getCurrentStock()));
        assertFalse(inventoryTransactionRepository.existsByReferenceTypeAndReferenceId(ReferenceType.SALE, draft.getId()));
        assertTrue(journalEntryRepository.findByReferenceTypeAndReferenceId(TransactionType.ADJUSTMENT, draft.getId()).isEmpty());
        SalesOrderResponseDTO persisted = salesService.getOrderById(draft.getId());
        assertEquals(SalesOrderStatus.DRAFT, persisted.getOrderStatus());
        assertFalse(Boolean.TRUE.equals(persisted.getStockDeducted()));
        assertEquals(0, BigDecimal.ZERO.compareTo(customerService.getCustomerById(customer.getId()).getOutstandingBalance()));
    }

    @Test
    void millingPostRollback_missingSecondOutputCategory_rollsBackFirstOutput() {
        FarmerResponseDTO farmer = farmerService.registerFarmer(new FarmerRequestDTO(
                "Tx Farmer", uniquePhone(), null, "V1", "M1", "Nalgonda", "TS", "508001"));
        ProcurementResponseDTO proc = procurementService.createProcurement(new ProcurementRequestDTO(
                farmer.getId(), LocalDate.now(), "BPT",
                new BigDecimal("200.000"), BigDecimal.ZERO,
                new BigDecimal("20.00"), BigDecimal.ZERO, null, null));

        // Only HEAD_RICE exists; BROKEN_RICE is intentionally missing
        InventoryItemResponseDTO headRice = inventoryService.createInventoryItem(new InventoryItemRequestDTO(
                "TX-HR", "Tx Head Rice", InventoryCategory.HEAD_RICE, UnitOfMeasurement.KG,
                BigDecimal.ZERO, BigDecimal.ZERO, new BigDecimal("1000.000"),
                new BigDecimal("50.00"), "MILL_OWNED"));

        MillingBatchResponseDTO batch = millingBatchService.createMillingBatch(new MillingBatchRequestDTO(
                farmer.getId(), proc.getId(), MillingType.DIRECT_PROCUREMENT, LocalDate.now(),
                "BPT",
                new BigDecimal("150.000"), new BigDecimal("90.000"),
                new BigDecimal("20.000"), BigDecimal.ZERO, BigDecimal.ZERO,
                BigDecimal.ZERO, BigDecimal.ZERO, "Rollback check"));

        assertThrows(ResourceNotFoundException.class, () -> millingInventoryService.postMillingBatchOutput(batch.getId()));

        // Verify HEAD_RICE increment rolled back completely
        assertEquals(0, BigDecimal.ZERO.compareTo(inventoryService.getInventoryItemById(headRice.getId()).getCurrentStock()));
        assertFalse(inventoryTransactionRepository.existsByReferenceTypeAndReferenceId(ReferenceType.MILLING, batch.getId()));
    }

    @Test
    void repeatedMillingPostAndSalesCancel_preserveExactStockAndLedgerCounts() {
        FarmerResponseDTO farmer = farmerService.registerFarmer(new FarmerRequestDTO(
                "Tx Idempotent Farmer", uniquePhone(), null, "V1", "M1", "Nalgonda", "TS", "508001"));
        ProcurementResponseDTO proc = procurementService.createProcurement(new ProcurementRequestDTO(
                farmer.getId(), LocalDate.now(), "Sona",
                new BigDecimal("300.000"), BigDecimal.ZERO,
                new BigDecimal("20.00"), BigDecimal.ZERO, null, null));
        InventoryItemResponseDTO headRice = inventoryService.createInventoryItem(new InventoryItemRequestDTO(
                "TX-IDEM-HR", "Tx Idempotent HR", InventoryCategory.HEAD_RICE, UnitOfMeasurement.KG,
                BigDecimal.ZERO, BigDecimal.ZERO, new BigDecimal("1000.000"),
                new BigDecimal("48.00"), "MILL_OWNED"));

        MillingBatchResponseDTO batch = millingBatchService.createMillingBatch(new MillingBatchRequestDTO(
                farmer.getId(), proc.getId(), MillingType.DIRECT_PROCUREMENT, LocalDate.now(),
                "Sona",
                new BigDecimal("100.000"), new BigDecimal("65.000"),
                BigDecimal.ZERO, BigDecimal.ZERO, BigDecimal.ZERO,
                BigDecimal.ZERO, BigDecimal.ZERO, "Idempotent post"));

        MillingBatchInventoryResponseDTO p1 = millingInventoryService.postMillingBatchOutput(batch.getId());
        MillingBatchInventoryResponseDTO p2 = millingInventoryService.postMillingBatchOutput(batch.getId());
        assertFalse(p1.isAlreadyPosted());
        assertTrue(p2.isAlreadyPosted());
        assertEquals(1, inventoryTransactionRepository.findByReferenceTypeAndReferenceIdOrderByIdAsc(ReferenceType.MILLING, batch.getId()).size());
        assertEquals(0, new BigDecimal("65.000").compareTo(inventoryService.getInventoryItemById(headRice.getId()).getCurrentStock()));

        // Sales duplicate confirm and duplicate cancel
        CustomerResponseDTO customer = customerService.createCustomer(new CustomerRequestDTO(
                "Tx Idempotent Customer", CustomerType.RETAIL, uniquePhone(), null, null,
                "Road 2", "Hyd", "TS", "500001", null, new BigDecimal("50000.00"), null));
        SalesOrderResponseDTO order = salesService.createOrder(new SalesOrderRequestDTO(
                customer.getId(), LocalDate.now(), null, BigDecimal.ZERO, "Idempotent sale",
                List.of(new SalesOrderItemRequestDTO(headRice.getId(), new BigDecimal("15.000"), new BigDecimal("60.00"), BigDecimal.ZERO, BigDecimal.ZERO))));
        salesService.confirmOrder(order.getId());
        assertThrows(IllegalArgumentException.class, () -> salesService.confirmOrder(order.getId()));
        assertEquals(0, new BigDecimal("50.000").compareTo(inventoryService.getInventoryItemById(headRice.getId()).getCurrentStock()));

        salesService.cancelOrder(order.getId());
        assertThrows(IllegalArgumentException.class, () -> salesService.cancelOrder(order.getId()));
        assertEquals(0, new BigDecimal("65.000").compareTo(inventoryService.getInventoryItemById(headRice.getId()).getCurrentStock()));
        assertEquals(0, BigDecimal.ZERO.compareTo(customerService.getCustomerById(customer.getId()).getOutstandingBalance()));
    }

    @Test
    void inventoryNeverBecomesNegative_andJournalReversalScopedByTypeAndId() {
        InventoryItemResponseDTO item = inventoryService.createInventoryItem(new InventoryItemRequestDTO(
                "TX-NEG", "Tx Non-Negative", InventoryCategory.GUNNY_BAGS, UnitOfMeasurement.BAG,
                new BigDecimal("10.000"), BigDecimal.ZERO, new BigDecimal("100.000"),
                new BigDecimal("30.00"), "MILL_OWNED"));

        assertThrows(InsufficientStockException.class, () -> inventoryService.reduceStock(
                item.getId(), new StockOperationRequestDTO(new BigDecimal("11.000"), null, ReferenceType.MANUAL, null, "Overdraw")));
        assertThrows(IllegalArgumentException.class, () -> inventoryService.adjustStock(
                item.getId(), new StockAdjustmentRequestDTO(new BigDecimal("10.000"), "No-op", null)));
        assertTrue(inventoryService.getInventoryItemById(item.getId()).getCurrentStock().compareTo(BigDecimal.ZERO) >= 0);

        // Two posted JEs sharing the same referenceId (777L) but different referenceTypes
        Account cash = accountRepository.findByAccountCode("CASH-001").orElseThrow();
        Account rev = accountRepository.findByAccountCode("REV-001").orElseThrow();

        JournalEntry jeIncome = journalEntryService.createEntry("JE-TX-INC-777", "Income ref 777", TransactionType.INCOME, 777L);
        jeIncome.addLine(line(cash, new BigDecimal("500.00"), BigDecimal.ZERO));
        jeIncome.addLine(line(rev, BigDecimal.ZERO, new BigDecimal("500.00")));
        jeIncome = journalEntryRepository.save(jeIncome);
        journalEntryService.postEntry(jeIncome.getId());

        JournalEntry jeAdj = journalEntryService.createEntry("JE-TX-ADJ-777", "Adjustment ref 777", TransactionType.ADJUSTMENT, 777L);
        jeAdj.addLine(line(cash, new BigDecimal("200.00"), BigDecimal.ZERO));
        jeAdj.addLine(line(rev, BigDecimal.ZERO, new BigDecimal("200.00")));
        jeAdj = journalEntryRepository.save(jeAdj);
        journalEntryService.postEntry(jeAdj.getId());

        // Reverse only ADJUSTMENT/777L; INCOME/777L must stay untouched
        List<JournalEntry> adjMatches = journalEntryRepository.findByReferenceTypeAndReferenceId(TransactionType.ADJUSTMENT, 777L);
        assertEquals(1, adjMatches.size());
        journalEntryService.reverseEntry(adjMatches.get(0).getId());

        JournalEntry incomeAfter = journalEntryRepository.findByReferenceTypeAndReferenceId(TransactionType.INCOME, 777L).get(0);
        assertFalse(Boolean.TRUE.equals(incomeAfter.getReversed()));
        assertTrue(Boolean.TRUE.equals(journalEntryService.getEntryById(jeAdj.getId()).getReversed()));
    }

    private JournalEntryLine line(Account account, BigDecimal debit, BigDecimal credit) {
        JournalEntryLine l = new JournalEntryLine();
        l.setAccount(account);
        l.setDebitAmount(debit);
        l.setCreditAmount(credit);
        return l;
    }
}
