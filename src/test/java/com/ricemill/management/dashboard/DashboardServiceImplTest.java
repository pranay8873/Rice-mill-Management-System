package com.ricemill.management.dashboard;

import com.ricemill.management.accounting.enums.AccountType;
import com.ricemill.management.accounting.entity.Account;
import com.ricemill.management.dashboard.dto.*;
import com.ricemill.management.dashboard.service.DashboardService;
import com.ricemill.management.dashboard.service.impl.DashboardServiceImpl;
import com.ricemill.management.farmer.entity.Farmer;
import com.ricemill.management.farmer.repository.FarmerRepository;
import com.ricemill.management.procurement.entity.Procurement;
import com.ricemill.management.procurement.repository.ProcurementRepository;
import com.ricemill.management.sales.entity.SalesOrder;
import com.ricemill.management.sales.repository.SalesOrderRepository;
import com.ricemill.management.customer.entity.Customer;
import com.ricemill.management.inventory.entity.InventoryItem;
import com.ricemill.management.inventory.repository.InventoryItemRepository;
import com.ricemill.management.milling.entity.MillingBatch;
import com.ricemill.management.milling.repository.MillingBatchRepository;
import com.ricemill.management.milling.enums.OwnershipType;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.*;

import com.ricemill.management.accounting.repository.JournalEntryRepository;
import com.ricemill.management.accounting.service.report.AccountingReportService;
import com.ricemill.management.accounting.repository.AccountRepository;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

/**
 * Unit tests for DashboardServiceImpl date filtering and balance calculations.
 */
class DashboardServiceImplTest {

    private DashboardService dashboardService;
    private FarmerRepository farmerRepositoryMock;
    private ProcurementRepository procurementRepositoryMock;
    private SalesOrderRepository salesOrderRepositoryMock;
    private JournalEntryRepository journalEntryRepositoryMock;
    private InventoryItemRepository inventoryItemRepositoryMock;
    private MillingBatchRepository millingBatchRepositoryMock;
    private AccountingReportService accountingReportServiceMock;
    private AccountRepository accountRepositoryMock;

    @BeforeEach
    void setUp() {
        farmerRepositoryMock = Mockito.mock(FarmerRepository.class);
        procurementRepositoryMock = Mockito.mock(ProcurementRepository.class);
        salesOrderRepositoryMock = Mockito.mock(SalesOrderRepository.class);
        journalEntryRepositoryMock = Mockito.mock(JournalEntryRepository.class);
        inventoryItemRepositoryMock = Mockito.mock(InventoryItemRepository.class);
        millingBatchRepositoryMock = Mockito.mock(MillingBatchRepository.class);
        accountingReportServiceMock = Mockito.mock(AccountingReportService.class);
        accountRepositoryMock = Mockito.mock(AccountRepository.class);

        dashboardService = new DashboardServiceImpl(
            farmerRepositoryMock,
            procurementRepositoryMock,
            salesOrderRepositoryMock,
            journalEntryRepositoryMock,
            inventoryItemRepositoryMock,
            millingBatchRepositoryMock,
            accountingReportServiceMock,
            accountRepositoryMock
        );
    }

    @Test
    void getOverview_withNullDates_returnsAllRecords() {
        // Given
        when(farmerRepositoryMock.findAll()).thenReturn(Collections.emptyList());
        when(procurementRepositoryMock.findByActiveTrue()).thenReturn(Collections.emptyList());
        when(salesOrderRepositoryMock.findByActiveTrue()).thenReturn(Collections.emptyList());
        when(inventoryItemRepositoryMock.findByActiveTrue()).thenReturn(Collections.emptyList());
        when(millingBatchRepositoryMock.findByActiveTrue()).thenReturn(Collections.emptyList());

        // When
        DashboardOverviewDTO result = dashboardService.getOverview(null, null);

        // Then
        assertNotNull(result);
        assertEquals(0L, result.getTotalFarmers());
        assertEquals(0L, result.getActiveFarmers());
    }

    @Test
    void getOverview_withValidDates_filtersRecords() {
        // Given
        LocalDate testDate = LocalDate.of(2026, 1, 15);
        Farmer activeFarmer = new Farmer();
        activeFarmer.setId(1L);
        activeFarmer.setFarmerCode("FRM001");
        activeFarmer.setFullName("Test Farmer");
        activeFarmer.setCreatedAt(testDate.atStartOfDay());
        activeFarmer.setActive(true);

        Farmer inactiveFarmer = new Farmer();
        inactiveFarmer.setId(2L);
        inactiveFarmer.setFarmerCode("FRM002");
        inactiveFarmer.setFullName("Inactive Farmer");
        inactiveFarmer.setCreatedAt(testDate.atStartOfDay());
        inactiveFarmer.setActive(false);

        when(farmerRepositoryMock.findAll()).thenReturn(Arrays.asList(activeFarmer, inactiveFarmer));

        // When
        DashboardOverviewDTO result = dashboardService.getOverview("2026-01-01", "2026-01-31");

        // Then
        assertNotNull(result);
        assertEquals(2L, result.getTotalFarmers());
        assertEquals(1L, result.getActiveFarmers());
    }

    @Test
    void getProcurementStats_withNullDates_returnsAllRecords() {
        // Given
        when(procurementRepositoryMock.findByActiveTrue()).thenReturn(Collections.emptyList());

        // When
        DashboardProcurementDTO result = dashboardService.getProcurementStats(null, null);

        // Then
        assertNotNull(result);
        assertEquals(0L, result.getProcurementCount());
    }

    @Test
    void getProcurementStats_withValidDates_filtersRecords() {
        // Given
        LocalDate testDate = LocalDate.of(2026, 6, 15);
        Procurement procurement = new Procurement();
        procurement.setId(1L);
        procurement.setProcurementCode("PROC-001");
        procurement.setProcurementDate(testDate);
        procurement.setPaddyVariety("White");
        procurement.setNetWeight(BigDecimal.valueOf(100));
        procurement.setTotalAmount(BigDecimal.valueOf(5000));
        procurement.setPaidAmount(BigDecimal.valueOf(4500));
        procurement.setActive(true);

        when(procurementRepositoryMock.findByActiveTrue()).thenReturn(Collections.singletonList(procurement));

        // When
        DashboardProcurementDTO result = dashboardService.getProcurementStats("2026-06-01", "2026-06-30");

        // Then
        assertNotNull(result);
        assertEquals(1L, result.getProcurementCount());
        assertEquals(BigDecimal.valueOf(100), result.getTotalQuantity());
    }

    @Test
    void getMillingStats_withNullDates_returnsAllRecords() {
        // Given
        when(millingBatchRepositoryMock.findByActiveTrue()).thenReturn(Collections.emptyList());

        // When
        DashboardMillingDTO result = dashboardService.getMillingStats(null, null);

        // Then
        assertNotNull(result);
        assertEquals(0L, result.getTotalOperations());
    }

    @Test
    void getMillingStats_withValidDates_filtersRecords() {
        // Given
        LocalDate testDate = LocalDate.of(2026, 3, 10);
        MillingBatch batch = new MillingBatch();
        batch.setId(1L);
        batch.setBatchCode("MILL-001");
        batch.setMillingDate(testDate);
        batch.setPaddyVariety("White");
        batch.setInputPaddyWeight(BigDecimal.valueOf(500));
        batch.setHeadRiceWeight(BigDecimal.valueOf(250));
        batch.setBrokenRiceWeight(BigDecimal.valueOf(50));
        batch.setBranWeight(BigDecimal.valueOf(30));
        batch.setHuskWeight(BigDecimal.valueOf(170));
        batch.setTotalOutputWeight(BigDecimal.valueOf(450));
        batch.setActive(true);

        when(millingBatchRepositoryMock.findByActiveTrue()).thenReturn(Collections.singletonList(batch));

        // When
        DashboardMillingDTO result = dashboardService.getMillingStats("2026-03-01", "2026-03-31");

        // Then
        assertNotNull(result);
        assertEquals(1L, result.getTotalOperations());
        assertEquals(BigDecimal.valueOf(500), result.getTotalPaddyProcessed());
    }

    @Test
    void getInventoryStats_withNullDates_returnsAllRecords() {
        // Given
        when(inventoryItemRepositoryMock.findByActiveTrue()).thenReturn(Collections.emptyList());

        // When
        DashboardInventoryDTO result = dashboardService.getInventoryStats(null, null);

        // Then
        assertNotNull(result);
        assertEquals(0L, result.getTotalItems());
    }

    @Test
    void getInventoryStats_withValidDates_filtersRecords() {
        // Given
        LocalDate testDate = LocalDate.of(2026, 5, 20);
        InventoryItem item = new InventoryItem();
        item.setId(1L);
        item.setItemCode("ITM001");
        item.setItemName("Paddy");
        item.setCategory(com.ricemill.management.inventory.enums.InventoryCategory.PADDY);
        item.setOwnershipType(com.ricemill.management.milling.enums.OwnershipType.MILL_OWNED);
        item.setUnitOfMeasurement(com.ricemill.management.inventory.enums.UnitOfMeasurement.KG);
        item.setCurrentStock(BigDecimal.valueOf(500));
        item.setMinimumStockLevel(BigDecimal.valueOf(100));
        item.setMaximumStockLevel(BigDecimal.valueOf(1000));
        item.setUnitCost(BigDecimal.valueOf(20));
        item.setCreatedAt(testDate.atStartOfDay());
        item.setActive(true);

        when(inventoryItemRepositoryMock.findByActiveTrue()).thenReturn(Collections.singletonList(item));

        // When
        DashboardInventoryDTO result = dashboardService.getInventoryStats("2026-05-01", "2026-05-31");

        // Then
        assertNotNull(result);
        assertEquals(1L, result.getTotalItems());
        assertEquals(BigDecimal.valueOf(500), result.getAvailableStock());
        assertEquals(0L, result.getLowStockCount());
        assertEquals(0L, result.getOutOfStockCount());
    }

    @Test
    void getSalesStats_withNullDates_returnsAllRecords() {
        // Given
        when(salesOrderRepositoryMock.findByActiveTrue()).thenReturn(Collections.emptyList());

        // When
        DashboardSalesDTO result = dashboardService.getSalesStats(null, null);

        // Then
        assertNotNull(result);
        assertEquals(0L, result.getTotalSalesCount());
    }

    @Test
    void getSalesStats_withValidDates_filtersRecords() {
        // Given
        LocalDate testDate = LocalDate.of(2026, 7, 15);
        SalesOrder sales = new SalesOrder();
        sales.setId(1L);
        sales.setOrderNumber("SO001");
        sales.setOrderDate(testDate);
        sales.setTotalAmount(BigDecimal.valueOf(1000));
        sales.setPaidAmount(BigDecimal.valueOf(1000));
        // Set a minimal customer to avoid NPE in getSalesStats
        com.ricemill.management.customer.entity.Customer customer = new com.ricemill.management.customer.entity.Customer();
        customer.setId(1L);
        customer.setCustomerCode("CUST-001");
        customer.setCustomerName("Test Customer");
        sales.setCustomer(customer);
        sales.setOrderStatus(com.ricemill.management.sales.enums.SalesOrderStatus.COMPLETED);
        sales.setActive(true);

        when(salesOrderRepositoryMock.findByActiveTrue()).thenReturn(Collections.singletonList(sales));

        // When
        DashboardSalesDTO result = dashboardService.getSalesStats("2026-07-01", "2026-07-31");

        // Then
        assertNotNull(result);
        assertEquals(1L, result.getTotalSalesCount());
        assertEquals(BigDecimal.valueOf(1000), result.getTotalSalesAmount());
    }

    @Test
    void getAccountingStats_withNullDates_returnsDefaultValues() {
        // Given
        when(accountingReportServiceMock.getIncomeSummary(any(), any())).thenReturn(BigDecimal.ZERO);
        when(accountingReportServiceMock.getExpenseSummary(any(), any())).thenReturn(BigDecimal.ZERO);
        when(accountingReportServiceMock.getAccountsReceivable()).thenReturn(BigDecimal.ZERO);
        when(accountingReportServiceMock.getAccountsPayable()).thenReturn(BigDecimal.ZERO);

        // When
        DashboardAccountingDTO result = dashboardService.getAccountingStats(null, null);

        // Then
        assertNotNull(result);
        assertEquals(BigDecimal.ZERO, result.getTotalIncome());
        assertEquals(BigDecimal.ZERO, result.getTotalExpenses());
        assertEquals(BigDecimal.ZERO, result.getCashBalance());
        assertEquals(BigDecimal.ZERO, result.getBankBalance());
    }

    @Test
    void getAccountingStats_withValidDates_usesAccountBalances() {
        // Given
        LocalDate testDate = LocalDate.of(2026, 8, 15);
        Account cashAccount = new Account();
        cashAccount.setId(1L);
        cashAccount.setAccountCode("CASH-001");
        cashAccount.setAccountName("Cash on Hand");
        cashAccount.setAccountType(AccountType.ASSET);
        cashAccount.setCurrentBalance(BigDecimal.valueOf(10000));
        cashAccount.setIsActive(true);

        Account bankAccount = new Account();
        bankAccount.setId(2L);
        bankAccount.setAccountCode("BANK-001");
        bankAccount.setAccountName("Bank Account");
        bankAccount.setAccountType(AccountType.ASSET);
        bankAccount.setCurrentBalance(BigDecimal.valueOf(50000));
        bankAccount.setIsActive(true);

        List<Account> accounts = Arrays.asList(cashAccount, bankAccount);
        when(accountRepositoryMock.findByIsActiveTrueOrderByAccountCodeAsc()).thenReturn(accounts);
        when(accountingReportServiceMock.getIncomeSummary(any(), any())).thenReturn(BigDecimal.valueOf(20000));
        when(accountingReportServiceMock.getExpenseSummary(any(), any())).thenReturn(BigDecimal.valueOf(5000));
        when(accountingReportServiceMock.getAccountsReceivable()).thenReturn(BigDecimal.valueOf(3000));
        when(accountingReportServiceMock.getAccountsPayable()).thenReturn(BigDecimal.valueOf(2000));

        // When
        DashboardAccountingDTO result = dashboardService.getAccountingStats("2026-08-01", "2026-08-31");

        // Then
        assertNotNull(result);
        assertEquals(BigDecimal.valueOf(10000), result.getCashBalance());
        assertEquals(BigDecimal.valueOf(50000), result.getBankBalance());
        assertEquals(BigDecimal.valueOf(20000), result.getTotalIncome());
        assertEquals(BigDecimal.valueOf(5000), result.getTotalExpenses());
        assertEquals(BigDecimal.valueOf(3000), result.getReceivables());
        assertEquals(BigDecimal.valueOf(2000), result.getPayables());
    }

    @Test
    void getRecentActivities_withNullDates_returnsAllActivities() {
        // Given
        when(farmerRepositoryMock.findByActiveTrue()).thenReturn(Collections.emptyList());
        when(procurementRepositoryMock.findByActiveTrue()).thenReturn(Collections.emptyList());
        when(salesOrderRepositoryMock.findByActiveTrue()).thenReturn(Collections.emptyList());

        // When
        List<DashboardRecentActivityDTO> result = dashboardService.getRecentActivities(null, null);

        // Then
        assertNotNull(result);
        assertTrue(result.isEmpty());
    }

    @Test
    void getRecentActivities_withValidDates_filtersActivities() {
        // Given
        LocalDate testDate = LocalDate.of(2026, 9, 1);
        Farmer farmer = new Farmer();
        farmer.setId(1L);
        farmer.setFarmerCode("FRM001");
        farmer.setFullName("Test Farmer");
        farmer.setCreatedAt(testDate.atStartOfDay());
        farmer.setActive(true);

        when(farmerRepositoryMock.findByActiveTrue()).thenReturn(Collections.singletonList(farmer));

        // When
        List<DashboardRecentActivityDTO> result = dashboardService.getRecentActivities("2026-09-01", "2026-09-30");

        // Then
        assertNotNull(result);
        assertEquals(1, result.size());
        assertEquals("Farmer-1", result.get(0).getActivityId());
    }

    @Test
    void getSalesStats_excludesDraftAndCancelledFromRevenueButKeepsStatusSummary() {
        LocalDate testDate = LocalDate.of(2026, 7, 15);
        Customer customer = new Customer();
        customer.setId(1L);
        customer.setCustomerCode("CUST-001");
        customer.setCustomerName("Test Customer");

        SalesOrder confirmed = new SalesOrder();
        confirmed.setId(1L);
        confirmed.setOrderNumber("SO001");
        confirmed.setOrderDate(testDate);
        confirmed.setTotalAmount(BigDecimal.valueOf(1000));
        confirmed.setPaidAmount(BigDecimal.valueOf(600));
        confirmed.setCustomer(customer);
        confirmed.setOrderStatus(com.ricemill.management.sales.enums.SalesOrderStatus.CONFIRMED);
        confirmed.setActive(true);

        SalesOrder draft = new SalesOrder();
        draft.setId(2L);
        draft.setOrderNumber("SO002");
        draft.setOrderDate(testDate);
        draft.setTotalAmount(BigDecimal.valueOf(5000));
        draft.setPaidAmount(BigDecimal.ZERO);
        draft.setCustomer(customer);
        draft.setOrderStatus(com.ricemill.management.sales.enums.SalesOrderStatus.DRAFT);
        draft.setActive(true);

        SalesOrder cancelled = new SalesOrder();
        cancelled.setId(3L);
        cancelled.setOrderNumber("SO003");
        cancelled.setOrderDate(testDate);
        cancelled.setTotalAmount(BigDecimal.valueOf(2500));
        cancelled.setPaidAmount(BigDecimal.ZERO);
        cancelled.setCustomer(customer);
        cancelled.setOrderStatus(com.ricemill.management.sales.enums.SalesOrderStatus.CANCELLED);
        cancelled.setActive(true);

        when(salesOrderRepositoryMock.findByActiveTrue()).thenReturn(Arrays.asList(confirmed, draft, cancelled));

        DashboardSalesDTO result = dashboardService.getSalesStats("2026-07-01", "2026-07-31");

        assertEquals(1L, result.getTotalSalesCount());
        assertEquals(BigDecimal.valueOf(1000), result.getTotalSalesAmount());
        assertEquals(BigDecimal.valueOf(600), result.getTotalAmountReceived());
        assertEquals(BigDecimal.valueOf(400), result.getTotalOutstandingPayments());
        assertTrue(result.getStatusSummary().contains("CONFIRMED(1)"));
        assertTrue(result.getStatusSummary().contains("DRAFT(1)"));
        assertTrue(result.getStatusSummary().contains("CANCELLED(1)"));
    }

    @Test
    void getOverview_excludesDraftAndCancelledSales() {
        LocalDate testDate = LocalDate.of(2026, 7, 15);
        Customer customer1 = new Customer();
        customer1.setId(1L);
        Customer customer2 = new Customer();
        customer2.setId(2L);

        SalesOrder completed = new SalesOrder();
        completed.setCustomer(customer1);
        completed.setOrderDate(testDate);
        completed.setOrderStatus(com.ricemill.management.sales.enums.SalesOrderStatus.COMPLETED);
        completed.setTotalAmount(BigDecimal.valueOf(1200));

        SalesOrder draft = new SalesOrder();
        draft.setCustomer(customer2);
        draft.setOrderDate(testDate);
        draft.setOrderStatus(com.ricemill.management.sales.enums.SalesOrderStatus.DRAFT);
        draft.setTotalAmount(BigDecimal.valueOf(9000));

        when(farmerRepositoryMock.findAll()).thenReturn(Collections.emptyList());
        when(procurementRepositoryMock.findByActiveTrue()).thenReturn(Collections.emptyList());
        when(salesOrderRepositoryMock.findByActiveTrue()).thenReturn(Arrays.asList(completed, draft));
        when(inventoryItemRepositoryMock.findByActiveTrue()).thenReturn(Collections.emptyList());
        when(millingBatchRepositoryMock.findByActiveTrue()).thenReturn(Collections.emptyList());

        DashboardOverviewDTO result = dashboardService.getOverview("2026-07-01", "2026-07-31");

        assertEquals(1L, result.getTotalCustomers());
        assertEquals(1L, result.getTotalSales());
        assertEquals(BigDecimal.valueOf(1200), result.getTotalSalesRevenue());
    }

    @Test
    void getRecentActivities_handlesNullActivityDatesWithoutNpe() {
        Farmer withDate = new Farmer();
        withDate.setId(1L);
        withDate.setFarmerCode("FRM001");
        withDate.setFullName("Dated Farmer");
        withDate.setCreatedAt(LocalDateTime.of(2026, 9, 1, 10, 0));
        withDate.setActive(true);

        Farmer withoutDate = new Farmer();
        withoutDate.setId(2L);
        withoutDate.setFarmerCode("FRM002");
        withoutDate.setFullName("Undated Farmer");
        withoutDate.setCreatedAt(null);
        withoutDate.setActive(true);

        when(farmerRepositoryMock.findByActiveTrue()).thenReturn(Arrays.asList(withoutDate, withDate));
        when(procurementRepositoryMock.findByActiveTrue()).thenReturn(Collections.emptyList());
        when(salesOrderRepositoryMock.findByActiveTrue()).thenReturn(Collections.emptyList());

        List<DashboardRecentActivityDTO> result = dashboardService.getRecentActivities(null, null);

        assertEquals(2, result.size());
        assertEquals("Farmer-1", result.get(0).getActivityId());
        assertEquals("Farmer-2", result.get(1).getActivityId());
    }
}