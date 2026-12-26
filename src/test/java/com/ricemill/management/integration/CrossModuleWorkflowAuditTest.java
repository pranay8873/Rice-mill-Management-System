package com.ricemill.management.integration;

import com.ricemill.management.accounting.dto.report.ProfitLossDTO;
import com.ricemill.management.accounting.entity.Account;
import com.ricemill.management.accounting.entity.JournalEntry;
import com.ricemill.management.accounting.enums.AccountType;
import com.ricemill.management.accounting.enums.TransactionType;
import com.ricemill.management.accounting.repository.AccountRepository;
import com.ricemill.management.accounting.repository.JournalEntryRepository;
import com.ricemill.management.accounting.service.report.AccountingReportService;
import com.ricemill.management.common.exception.InsufficientStockException;
import com.ricemill.management.common.exception.ResourceNotFoundException;
import com.ricemill.management.customer.dto.request.CustomerRequestDTO;
import com.ricemill.management.customer.dto.response.CustomerResponseDTO;
import com.ricemill.management.customer.enums.CustomerType;
import com.ricemill.management.customer.service.CustomerService;
import com.ricemill.management.dashboard.dto.DashboardOverviewDTO;
import com.ricemill.management.dashboard.dto.DashboardSalesDTO;
import com.ricemill.management.dashboard.service.DashboardService;
import com.ricemill.management.farmer.dto.request.FarmerRequestDTO;
import com.ricemill.management.farmer.dto.response.FarmerResponseDTO;
import com.ricemill.management.farmer.service.FarmerService;
import com.ricemill.management.inventory.dto.request.InventoryItemRequestDTO;
import com.ricemill.management.inventory.dto.response.InventoryItemResponseDTO;
import com.ricemill.management.inventory.dto.response.MillingBatchInventoryResponseDTO;
import com.ricemill.management.inventory.enums.InventoryCategory;
import com.ricemill.management.inventory.enums.UnitOfMeasurement;
import com.ricemill.management.inventory.service.InventoryService;
import com.ricemill.management.inventory.service.MillingInventoryService;
import com.ricemill.management.milling.dto.request.MillingBatchRequestDTO;
import com.ricemill.management.milling.dto.response.MillingBatchResponseDTO;
import com.ricemill.management.milling.enums.MillingType;
import com.ricemill.management.milling.service.MillingBatchService;
import com.ricemill.management.procurement.dto.request.ProcurementRequestDTO;
import com.ricemill.management.procurement.dto.response.FarmerProcurementSummaryDTO;
import com.ricemill.management.procurement.dto.response.ProcurementResponseDTO;
import com.ricemill.management.procurement.enums.PaymentStatus;
import com.ricemill.management.procurement.service.ProcurementService;
import com.ricemill.management.sales.dto.request.SalesOrderItemRequestDTO;
import com.ricemill.management.sales.dto.request.SalesOrderRequestDTO;
import com.ricemill.management.sales.dto.request.SalesPaymentRequestDTO;
import com.ricemill.management.sales.dto.response.SalesOrderResponseDTO;
import com.ricemill.management.sales.enums.SalesOrderStatus;
import com.ricemill.management.sales.service.SalesService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/**
 * End-to-end cross-module integration audit covering Scenarios A-D and regression tests
 * for procurement update journal numbering, cross-module JE reversal isolation, and
 * dashboard financial accuracy.
 */
@SpringBootTest
@ActiveProfiles("test")
@Transactional
class CrossModuleWorkflowAuditTest {

    @Autowired private FarmerService farmerService;
    @Autowired private ProcurementService procurementService;
    @Autowired private MillingBatchService millingBatchService;
    @Autowired private InventoryService inventoryService;
    @Autowired private MillingInventoryService millingInventoryService;
    @Autowired private CustomerService customerService;
    @Autowired private SalesService salesService;
    @Autowired private AccountingReportService accountingReportService;
    @Autowired private DashboardService dashboardService;
    @Autowired private AccountRepository accountRepository;
    @Autowired private JournalEntryRepository journalEntryRepository;

    @BeforeEach
    void ensureCoreAccounts() {
        ensureAccount("INV-001", "Inventory", AccountType.ASSET);
        ensureAccount("AP-001", "Accounts Payable", AccountType.LIABILITY);
        ensureAccount("CASH-001", "Cash on Hand", AccountType.ASSET);
        ensureAccount("AR-001", "Accounts Receivable", AccountType.ASSET);
        ensureAccount("REV-001", "Sales Revenue", AccountType.INCOME);
        ensureAccount("ADV-001", "Customer Advances", AccountType.LIABILITY);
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
            return accountRepository.saveAndFlush(a);
        });
    }

    private FarmerResponseDTO registerFarmer(String name, String phone) {
        FarmerRequestDTO req = new FarmerRequestDTO(
                name, phone, null, "AuditVillage", "AuditMandal", "Nalgonda", "Telangana", "508001");
        return farmerService.registerFarmer(req);
    }

    private InventoryItemResponseDTO createMillItem(String code, String name, InventoryCategory category,
                                                    BigDecimal openingStock, BigDecimal unitCost) {
        InventoryItemRequestDTO req = new InventoryItemRequestDTO(
                code, name, category, UnitOfMeasurement.KG,
                openingStock, new BigDecimal("10.000"), new BigDecimal("100000.000"),
                unitCost, "MILL_OWNED");
        return inventoryService.createInventoryItem(req);
    }

    private CustomerResponseDTO createCustomer(String name, String phone, BigDecimal creditLimit) {
        CustomerRequestDTO req = new CustomerRequestDTO(
                name, CustomerType.WHOLESALE, phone, null, null,
                "Market Road", "Hyderabad", "Telangana", "500001", null, creditLimit, null);
        return customerService.createCustomer(req);
    }

    @Test
    void scenarioA_farmerProcurementMultipleUpdatesAndDeactivationGuard() {
        FarmerResponseDTO activeFarmer = registerFarmer("Audit Farmer A", "9876500001");
        FarmerResponseDTO inactiveFarmer = registerFarmer("Audit Inactive A", "9876500002");
        farmerService.deactivateFarmer(inactiveFarmer.getId());

        // Inactive farmer must be rejected from new procurement
        ProcurementRequestDTO inactiveReq = new ProcurementRequestDTO(
                inactiveFarmer.getId(), LocalDate.now(), "BPT-5204",
                new BigDecimal("100.000"), new BigDecimal("5.000"),
                new BigDecimal("25.00"), BigDecimal.ZERO, null, null);
        assertThrows(ResourceNotFoundException.class, () -> procurementService.createProcurement(inactiveReq));

        // Create valid procurement: net = 1000 - 50 = 950 kg, total = 950 * 24 = 22800.00, paid = 10000.00
        ProcurementRequestDTO createReq = new ProcurementRequestDTO(
                activeFarmer.getId(), LocalDate.now(), "BPT-5204",
                new BigDecimal("1000.000"), new BigDecimal("50.000"),
                new BigDecimal("24.00"), new BigDecimal("10000.00"), "TS05AB1234", "Audit lot");
        ProcurementResponseDTO created = procurementService.createProcurement(createReq);

        assertEquals(0, new BigDecimal("950.000").compareTo(created.getNetWeight()));
        assertEquals(0, new BigDecimal("22800.00").compareTo(created.getTotalAmount()));
        assertEquals(0, new BigDecimal("12800.00").compareTo(created.getBalanceAmount()));
        assertEquals(PaymentStatus.PARTIALLY_PAID, created.getPaymentStatus());

        // Regression test: update the SAME procurement TWICE within the same millisecond
        ProcurementRequestDTO update1 = new ProcurementRequestDTO(
                activeFarmer.getId(), LocalDate.now(), "BPT-5204",
                new BigDecimal("1100.000"), new BigDecimal("50.000"),
                new BigDecimal("24.00"), new BigDecimal("12000.00"), "TS05AB1234", "Update 1");
        ProcurementResponseDTO afterUpdate1 = procurementService.updateProcurement(created.getId(), update1);
        assertEquals(0, new BigDecimal("25200.00").compareTo(afterUpdate1.getTotalAmount()));

        ProcurementRequestDTO update2 = new ProcurementRequestDTO(
                activeFarmer.getId(), LocalDate.now(), "BPT-5204",
                new BigDecimal("1200.000"), new BigDecimal("50.000"),
                new BigDecimal("25.00"), new BigDecimal("15000.00"), "TS05AB1234", "Update 2");
        ProcurementResponseDTO afterUpdate2 = procurementService.updateProcurement(created.getId(), update2);
        assertEquals(0, new BigDecimal("28750.00").compareTo(afterUpdate2.getTotalAmount()));
        assertEquals(0, new BigDecimal("13750.00").compareTo(afterUpdate2.getBalanceAmount()));

        // Verify unique journal numbers and that earlier entries were reversed
        List<JournalEntry> entries = journalEntryRepository.findByReferenceTypeAndReferenceId(
                TransactionType.ADJUSTMENT, created.getId());
        String baseJn = "JE-PROC-" + created.getProcurementCode();
        assertTrue(entries.stream().anyMatch(e -> (baseJn + "-U1").equals(e.getJournalNumber()) && Boolean.TRUE.equals(e.getReversed())));
        assertTrue(entries.stream().anyMatch(e -> (baseJn + "-U2").equals(e.getJournalNumber()) && !Boolean.TRUE.equals(e.getReversed())));
        assertTrue(entries.stream().allMatch(e -> e.getJournalNumber().length() <= 30));

        // Verify farmer procurement summary matches latest values
        FarmerProcurementSummaryDTO summary = procurementService.getFarmerProcurementSummary(activeFarmer.getId());
        assertEquals(1L, summary.getTotalProcurementCount());
        assertEquals(0, new BigDecimal("1150.000").compareTo(summary.getTotalNetWeight()));
        assertEquals(0, new BigDecimal("28750.00").compareTo(summary.getTotalProcurementAmount()));
        assertEquals(0, new BigDecimal("15000.00").compareTo(summary.getTotalPaidAmount()));
        assertEquals(0, new BigDecimal("13750.00").compareTo(summary.getTotalBalanceAmount()));
    }

    @Test
    void scenarioB_procurementToMillingToInventoryIdempotentPosting() {
        FarmerResponseDTO farmer = registerFarmer("Audit Farmer B", "9876500010");
        ProcurementResponseDTO proc = procurementService.createProcurement(new ProcurementRequestDTO(
                farmer.getId(), LocalDate.now(), "Sona Masoori",
                new BigDecimal("1000.000"), BigDecimal.ZERO,
                new BigDecimal("22.00"), BigDecimal.ZERO, null, null));

        // Seed output inventory items required by MillingInventoryServiceImpl
        InventoryItemResponseDTO headRice = createMillItem("AUD-HR-1", "Audit Head Rice", InventoryCategory.HEAD_RICE, BigDecimal.ZERO, new BigDecimal("50.00"));
        InventoryItemResponseDTO brokenRice = createMillItem("AUD-BR-1", "Audit Broken Rice", InventoryCategory.BROKEN_RICE, BigDecimal.ZERO, new BigDecimal("28.00"));
        InventoryItemResponseDTO bran = createMillItem("AUD-BN-1", "Audit Bran", InventoryCategory.RICE_BRAN, BigDecimal.ZERO, new BigDecimal("18.00"));
        InventoryItemResponseDTO husk = createMillItem("AUD-HK-1", "Audit Husk", InventoryCategory.RICE_HUSK, BigDecimal.ZERO, new BigDecimal("5.00"));

        MillingBatchResponseDTO batch = millingBatchService.createMillingBatch(new MillingBatchRequestDTO(
                farmer.getId(), proc.getId(), MillingType.DIRECT_PROCUREMENT, LocalDate.now(),
                "Sona Masoori",
                new BigDecimal("800.000"),
                new BigDecimal("500.000"),
                new BigDecimal("80.000"),
                new BigDecimal("60.000"),
                new BigDecimal("140.000"),
                BigDecimal.ZERO, BigDecimal.ZERO, "Audit milling"));

        assertEquals(0, new BigDecimal("780.000").compareTo(batch.getTotalOutputWeight()));
        assertEquals(0, new BigDecimal("20.000").compareTo(batch.getProcessingLossWeight()));

        // First post books all 4 outputs
        MillingBatchInventoryResponseDTO post1 = millingInventoryService.postMillingBatchOutput(batch.getId());
        assertFalse(post1.isAlreadyPosted());
        assertEquals(4, post1.getItemsPosted());

        // Second post must be strictly idempotent
        MillingBatchInventoryResponseDTO post2 = millingInventoryService.postMillingBatchOutput(batch.getId());
        assertTrue(post2.isAlreadyPosted());
        assertEquals(0, post2.getItemsPosted());

        assertEquals(0, new BigDecimal("500.000").compareTo(inventoryService.getInventoryItemById(headRice.getId()).getCurrentStock()));
        assertEquals(0, new BigDecimal("80.000").compareTo(inventoryService.getInventoryItemById(brokenRice.getId()).getCurrentStock()));
        assertEquals(0, new BigDecimal("60.000").compareTo(inventoryService.getInventoryItemById(bran.getId()).getCurrentStock()));
        assertEquals(0, new BigDecimal("140.000").compareTo(inventoryService.getInventoryItemById(husk.getId()).getCurrentStock()));
    }

    @Test
    void scenarioC_salesStockPaymentAndCrossModuleReversalIsolation() {
        FarmerResponseDTO farmer = registerFarmer("Audit Farmer C", "9876500020");
        CustomerResponseDTO customer = createCustomer("Audit Customer C", "9876500021", new BigDecimal("50000.00"));
        InventoryItemResponseDTO rice = createMillItem("AUD-SALE-1", "Audit Sale Rice", InventoryCategory.HEAD_RICE, new BigDecimal("200.000"), new BigDecimal("40.00"));

        // Create procurement and sales order (verify reversal isolation regardless of matching IDs)
        ProcurementResponseDTO proc = procurementService.createProcurement(new ProcurementRequestDTO(
                farmer.getId(), LocalDate.now(), "BPT",
                new BigDecimal("500.000"), BigDecimal.ZERO,
                new BigDecimal("20.00"), new BigDecimal("2000.00"), null, null));

        // Draft order must not deduct stock or create receivable
        SalesOrderResponseDTO draft = salesService.createOrder(new SalesOrderRequestDTO(
                customer.getId(), LocalDate.now(), null, BigDecimal.ZERO, "Draft order",
                List.of(new SalesOrderItemRequestDTO(rice.getId(), new BigDecimal("50.000"), new BigDecimal("60.00"), BigDecimal.ZERO, BigDecimal.ZERO))));
        assertEquals(SalesOrderStatus.DRAFT, draft.getOrderStatus());
        assertEquals(0, new BigDecimal("200.000").compareTo(inventoryService.getInventoryItemById(rice.getId()).getCurrentStock()));
        assertEquals(0, BigDecimal.ZERO.compareTo(customerService.getCustomerById(customer.getId()).getOutstandingBalance()));

        // Over-selling must fail on confirmation
        SalesOrderResponseDTO tooBig = salesService.createOrder(new SalesOrderRequestDTO(
                customer.getId(), LocalDate.now(), null, BigDecimal.ZERO, "Oversell",
                List.of(new SalesOrderItemRequestDTO(rice.getId(), new BigDecimal("500.000"), new BigDecimal("60.00"), BigDecimal.ZERO, BigDecimal.ZERO))));
        assertThrows(InsufficientStockException.class, () -> salesService.confirmOrder(tooBig.getId()));

        // Confirm valid order: stock 200 -> 150, AR = 3000.00
        SalesOrderResponseDTO confirmed = salesService.confirmOrder(draft.getId());
        assertEquals(SalesOrderStatus.CONFIRMED, confirmed.getOrderStatus());
        assertEquals(0, new BigDecimal("150.000").compareTo(inventoryService.getInventoryItemById(rice.getId()).getCurrentStock()));
        assertEquals(0, new BigDecimal("3000.00").compareTo(customerService.getCustomerById(customer.getId()).getOutstandingBalance()));

        // Partial payment: 1000.00 -> AR = 2000.00
        salesService.recordPayment(confirmed.getId(), new SalesPaymentRequestDTO(new BigDecimal("1000.00"), "Part payment"));
        assertEquals(0, new BigDecimal("2000.00").compareTo(customerService.getCustomerById(customer.getId()).getOutstandingBalance()));

        // If procurement & order happen to share the same ID, cancelling the order must NEVER reverse procurement JE
        salesService.cancelOrder(confirmed.getId());
        assertEquals(0, new BigDecimal("200.000").compareTo(inventoryService.getInventoryItemById(rice.getId()).getCurrentStock()));

        List<JournalEntry> procEntries = journalEntryRepository.findByReferenceTypeAndReferenceId(TransactionType.ADJUSTMENT, proc.getId());
        JournalEntry procJe = procEntries.stream()
                .filter(e -> ("JE-PROC-" + proc.getProcurementCode()).equals(e.getJournalNumber()))
                .findFirst().orElseThrow();
        assertFalse(Boolean.TRUE.equals(procJe.getReversed()), "Cancelling a sales order must never reverse a procurement journal entry");

        // Deactivating procurement must also leave any confirmed order untouched
        SalesOrderResponseDTO secondOrder = salesService.createOrder(new SalesOrderRequestDTO(
                customer.getId(), LocalDate.now(), null, BigDecimal.ZERO, "Second order",
                List.of(new SalesOrderItemRequestDTO(rice.getId(), new BigDecimal("20.000"), new BigDecimal("60.00"), BigDecimal.ZERO, BigDecimal.ZERO))));
        SalesOrderResponseDTO secondConfirmed = salesService.confirmOrder(secondOrder.getId());
        procurementService.deactivateProcurement(proc.getId());

        JournalEntry orderJe = journalEntryRepository.findByReferenceTypeAndReferenceId(TransactionType.ADJUSTMENT, secondConfirmed.getId()).stream()
                .filter(e -> ("JE-SO-" + secondConfirmed.getOrderNumber()).equals(e.getJournalNumber()))
                .findFirst().orElseThrow();
        assertFalse(Boolean.TRUE.equals(orderJe.getReversed()), "Deactivating a procurement must never reverse a sales journal entry");
    }

    @Test
    void scenarioD_trialBalanceProfitLossAndDashboardConsistency() {
        FarmerResponseDTO activeFarmer = registerFarmer("Audit Farmer D1", "9876500030");
        FarmerResponseDTO inactiveFarmer = registerFarmer("Audit Farmer D2", "9876500031");
        farmerService.deactivateFarmer(inactiveFarmer.getId());

        CustomerResponseDTO customer = createCustomer("Audit Customer D", "9876500032", new BigDecimal("100000.00"));
        InventoryItemResponseDTO rice = createMillItem("AUD-D-1", "Audit Rice D", InventoryCategory.HEAD_RICE, new BigDecimal("100.000"), new BigDecimal("40.00"));

        // Procurement: 100 kg * 25 = 2500 (paid 1000, AP 1500)
        procurementService.createProcurement(new ProcurementRequestDTO(
                activeFarmer.getId(), LocalDate.now(), "BPT",
                new BigDecimal("100.000"), BigDecimal.ZERO,
                new BigDecimal("25.00"), new BigDecimal("1000.00"), null, null));

        // Confirmed sale: 40 kg * 60 = 2400 (paid 900, AR 1500)
        SalesOrderResponseDTO sale = salesService.createOrder(new SalesOrderRequestDTO(
                customer.getId(), LocalDate.now(), null, BigDecimal.ZERO, "Recognized sale",
                List.of(new SalesOrderItemRequestDTO(rice.getId(), new BigDecimal("40.000"), new BigDecimal("60.00"), BigDecimal.ZERO, BigDecimal.ZERO))));
        salesService.confirmOrder(sale.getId());
        salesService.recordPayment(sale.getId(), new SalesPaymentRequestDTO(new BigDecimal("900.00"), "Paid"));

        // Draft sale: 10 kg * 60 = 600 (must NOT appear in dashboard revenue or P&L)
        salesService.createOrder(new SalesOrderRequestDTO(
                customer.getId(), LocalDate.now(), null, BigDecimal.ZERO, "Unconfirmed draft",
                List.of(new SalesOrderItemRequestDTO(rice.getId(), new BigDecimal("10.000"), new BigDecimal("60.00"), BigDecimal.ZERO, BigDecimal.ZERO))));

        // Trial Balance across all accounts must sum to 0.00 (total debits == total credits)
        List<Object[]> tb = accountingReportService.getTrialBalance(null, null);
        BigDecimal netTrialBalance = tb.stream()
                .map(row -> (BigDecimal) row[3])
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        assertEquals(0, BigDecimal.ZERO.compareTo(netTrialBalance), "Trial Balance must net to zero (debits == credits)");

        // P&L income matches recognized sales only
        ProfitLossDTO pnl = accountingReportService.getProfitLossStatement(null, null);
        assertEquals(0, new BigDecimal("2400.00").compareTo(pnl.getTotalIncome()));

        // Dashboard matches real DB records and excludes DRAFT order
        String today = LocalDate.now().toString();
        DashboardOverviewDTO overview = dashboardService.getOverview(today, today);
        assertTrue(overview.getTotalFarmers() >= 2);
        assertTrue(overview.getTotalFarmers() > overview.getActiveFarmers(), "Inactive farmer must be included in totalFarmers but excluded from activeFarmers");
        assertEquals(0, new BigDecimal("2400.00").compareTo(overview.getTotalSalesRevenue()));

        DashboardSalesDTO salesStats = dashboardService.getSalesStats(today, today);
        assertEquals(1L, salesStats.getTotalSalesCount());
        assertEquals(0, new BigDecimal("2400.00").compareTo(salesStats.getTotalSalesAmount()));
        assertEquals(0, new BigDecimal("900.00").compareTo(salesStats.getTotalAmountReceived()));
        assertEquals(0, new BigDecimal("1500.00").compareTo(salesStats.getTotalOutstandingPayments()));
    }
}
