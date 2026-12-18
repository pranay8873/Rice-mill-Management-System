package com.ricemill.management.dashboard.service.impl;

import com.ricemill.management.accounting.entity.JournalEntry;
import com.ricemill.management.accounting.repository.JournalEntryRepository;
import com.ricemill.management.accounting.service.report.AccountingReportService;
import com.ricemill.management.inventory.entity.InventoryItem;
import com.ricemill.management.inventory.repository.InventoryItemRepository;
import com.ricemill.management.milling.entity.MillingBatch;
import com.ricemill.management.milling.repository.MillingBatchRepository;
import com.ricemill.management.dashboard.dto.*;
import com.ricemill.management.dashboard.service.DashboardService;
import com.ricemill.management.farmer.entity.Farmer;
import com.ricemill.management.farmer.repository.FarmerRepository;
import com.ricemill.management.inventory.entity.InventoryItem;
import com.ricemill.management.procurement.entity.Procurement;
import com.ricemill.management.procurement.repository.ProcurementRepository;
import com.ricemill.management.reports.controller.AccountingReportController;
import com.ricemill.management.sales.entity.SalesOrder;
import com.ricemill.management.sales.repository.SalesOrderRepository;
import org.springframework.transaction.annotation.Transactional;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.stream.Collectors;
import java.util.HashSet;

import org.springframework.stereotype.Service;

/** Implementation of DashboardService using existing repositories. */
@Service
@Transactional(readOnly = true)
public class DashboardServiceImpl implements DashboardService {

    private final FarmerRepository farmerRepository;
    private final ProcurementRepository procurementRepository;
    private final SalesOrderRepository salesOrderRepository;
    private final JournalEntryRepository journalEntryRepository;
    private final InventoryItemRepository inventoryItemRepository;
    private final MillingBatchRepository millingBatchRepository;
    private final AccountingReportService accountingReportService;

    public DashboardServiceImpl(FarmerRepository farmerRepository,
                                ProcurementRepository procurementRepository,
                                SalesOrderRepository salesOrderRepository,
                                JournalEntryRepository journalEntryRepository,
                                InventoryItemRepository inventoryItemRepository,
                                MillingBatchRepository millingBatchRepository,
                                AccountingReportService accountingReportService) {
        this.farmerRepository = farmerRepository;
        this.procurementRepository = procurementRepository;
        this.salesOrderRepository = salesOrderRepository;
        this.journalEntryRepository = journalEntryRepository;
        this.inventoryItemRepository = inventoryItemRepository;
        this.millingBatchRepository = millingBatchRepository;
        this.accountingReportService = accountingReportService;
    }

    @Override
    public DashboardOverviewDTO getOverview() {
        DashboardOverviewDTO dto = new DashboardOverviewDTO();

        // Farmers
        List<Farmer> allFarmers = farmerRepository.findByActiveTrue();
        dto.setTotalFarmers((long) allFarmers.size());
        dto.setActiveFarmers((long) allFarmers.size());

        // Procurement
        List<Procurement> allProcurements = procurementRepository.findByActiveTrue();
        dto.setTotalProcurements((long) allProcurements.size());
        BigDecimal totalQty = BigDecimal.ZERO;
        BigDecimal totalValue = BigDecimal.ZERO;
        for (Procurement p : allProcurements) {
            totalQty = totalQty.add(p.getNetWeight());
            totalValue = totalValue.add(p.getTotalAmount());
        }
        dto.setTotalProcurementQuantity(totalQty);
        dto.setTotalProcurementValue(totalValue);

        // Customers - count distinct customers from sales orders
        Set<Long> customerIds = new HashSet<>();
        for (SalesOrder s : salesOrderRepository.findByActiveTrue()) {
            customerIds.add(s.getCustomer().getId());
        }
        dto.setTotalCustomers((long) customerIds.size());

        // Sales
        List<SalesOrder> allSales = salesOrderRepository.findByActiveTrue();
        dto.setTotalSales((long) allSales.size());
        BigDecimal totalRevenue = BigDecimal.ZERO;
        for (SalesOrder s : allSales) {
            totalRevenue = totalRevenue.add(s.getTotalAmount());
        }
        dto.setTotalSalesRevenue(totalRevenue);

        // Inventory
        List<InventoryItem> allItems = inventoryItemRepository.findByActiveTrue();
        dto.setTotalInventoryItems((long) allItems.size());
        BigDecimal totalStock = BigDecimal.ZERO;
        for (InventoryItem item : allItems) {
            totalStock = totalStock.add(item.getCurrentStock());
        }
        dto.setTotalAvailableStock(totalStock);

        // Milling
        List<MillingBatch> allBatches = millingBatchRepository.findByActiveTrue();
        dto.setTotalMillingRecords((long) allBatches.size());
        BigDecimal totalPaddy = BigDecimal.ZERO;
        for (MillingBatch batch : allBatches) {
            totalPaddy = totalPaddy.add(batch.getInputPaddyWeight());
        }
        dto.setTotalMillingQuantity(totalPaddy);

        return dto;
    }

    @Override
    public DashboardProcurementDTO getProcurementStats() {
        DashboardProcurementDTO dto = new DashboardProcurementDTO();

        List<Procurement> allProcurements = procurementRepository.findByActiveTrue();
        dto.setProcurementCount((long) allProcurements.size());

        BigDecimal totalQty = BigDecimal.ZERO;
        BigDecimal totalAmount = BigDecimal.ZERO;
        BigDecimal totalPaid = BigDecimal.ZERO;

        for (Procurement p : allProcurements) {
            totalQty = totalQty.add(p.getNetWeight());
            totalAmount = totalAmount.add(p.getTotalAmount());
            totalPaid = totalPaid.add(p.getPaidAmount());
        }

        dto.setTotalQuantity(totalQty);
        dto.setTotalAmount(totalAmount);
        dto.setTotalPaidAmount(totalPaid);
        dto.setTotalOutstanding(totalAmount.subtract(totalPaid));

        // Paddy variety summary - simple aggregation
        Map<String, BigDecimal> varietyMap = new LinkedHashMap<>();
        for (Procurement p : allProcurements) {
            String variety = p.getPaddyVariety();
            BigDecimal current = varietyMap.getOrDefault(variety, BigDecimal.ZERO);
            varietyMap.put(variety, current.add(p.getNetWeight()));
        }
        // Convert to string summary
        StringBuilder sb = new StringBuilder();
        int i = 0;
        for (Map.Entry<String, BigDecimal> entry : varietyMap.entrySet()) {
            if (i > 0) sb.append(", ");
            sb.append(entry.getKey()).append(": ").append(entry.getValue());
            i++;
        }
        dto.setPaddyVarietySummary(sb.toString());

        return dto;
    }

    @Override
    public DashboardMillingDTO getMillingStats() {
        DashboardMillingDTO dto = new DashboardMillingDTO();

        List<MillingBatch> allBatches = millingBatchRepository.findByActiveTrue();
        dto.setTotalOperations((long) allBatches.size());

        BigDecimal totalPaddy = BigDecimal.ZERO;
        BigDecimal totalRice = BigDecimal.ZERO;
        BigDecimal totalOutput = BigDecimal.ZERO;

        for (MillingBatch batch : allBatches) {
            totalPaddy = totalPaddy.add(batch.getInputPaddyWeight());
            totalRice = totalRice.add(batch.getHeadRiceWeight());
            totalOutput = totalOutput.add(batch.getTotalOutputWeight());
        }

        dto.setTotalPaddyProcessed(totalPaddy);
        dto.setTotalRiceOutput(totalRice);
        dto.setTotalByProductOutput(totalOutput.subtract(totalRice));

        if (totalPaddy.compareTo(BigDecimal.ZERO) > 0) {
            BigDecimal efficiency = totalRice.divide(totalPaddy, 4, java.math.RoundingMode.HALF_UP)
                    .multiply(new BigDecimal("100"));
            dto.setMillingEfficiency(efficiency);
        } else {
            dto.setMillingEfficiency(BigDecimal.ZERO);
        }

        dto.setStatusSummary("Milling batches: " + allBatches.size());

        return dto;
    }

    @Override
    public DashboardInventoryDTO getInventoryStats() {
        DashboardInventoryDTO dto = new DashboardInventoryDTO();

        List<InventoryItem> allItems = inventoryItemRepository.findByActiveTrue();
        dto.setTotalItems((long) allItems.size());

        BigDecimal totalStock = BigDecimal.ZERO;
        long lowStockCount = 0;
        long outOfStockCount = 0;

        for (InventoryItem item : allItems) {
            totalStock = totalStock.add(item.getCurrentStock());
            if (item.getCurrentStock().compareTo(item.getMinimumStockLevel()) <= 0
                    && item.getCurrentStock().compareTo(BigDecimal.ZERO) > 0) {
                lowStockCount++;
            }
            if (item.getCurrentStock().compareTo(BigDecimal.ZERO) == 0) {
                outOfStockCount++;
            }
        }

        dto.setAvailableStock(totalStock);
        dto.setLowStockCount(lowStockCount);
        dto.setOutOfStockCount(outOfStockCount);

        // Category summary
        Map<String, Long> categoryCount = new LinkedHashMap<>();
        for (InventoryItem item : allItems) {
            String category = item.getCategory().toString();
            categoryCount.put(category, categoryCount.getOrDefault(category, 0L) + 1);
        }
        StringBuilder sb = new StringBuilder();
        int i = 0;
        for (Map.Entry<String, Long> entry : categoryCount.entrySet()) {
            if (i > 0) sb.append(", ");
            sb.append(entry.getKey()).append("(").append(entry.getValue()).append(")");
            i++;
        }
        dto.setCategorySummary(sb.toString());

        dto.setPackagingSummary("Packaging items: " + categoryCount.getOrDefault("PACKAGING", 0L));

        return dto;
    }

    @Override
    public DashboardSalesDTO getSalesStats() {
        DashboardSalesDTO dto = new DashboardSalesDTO();

        List<SalesOrder> allSales = salesOrderRepository.findByActiveTrue();
        dto.setTotalSalesCount((long) allSales.size());

        BigDecimal totalAmount = BigDecimal.ZERO;
        BigDecimal totalReceived = BigDecimal.ZERO;

        for (SalesOrder s : allSales) {
            totalAmount = totalAmount.add(s.getTotalAmount());
            totalReceived = totalReceived.add(s.getPaidAmount());
        }

        dto.setTotalSalesAmount(totalAmount);
        dto.setTotalAmountReceived(totalReceived);
        dto.setTotalOutstandingPayments(totalAmount.subtract(totalReceived));

        // Sales by date summary
        Map<String, BigDecimal> dateMap = new LinkedHashMap<>();
        for (SalesOrder s : allSales) {
            String dateKey = s.getOrderDate().format(DateTimeFormatter.ISO_LOCAL_DATE);
            BigDecimal current = dateMap.getOrDefault(dateKey, BigDecimal.ZERO);
            dateMap.put(dateKey, current.add(s.getTotalAmount()));
        }
        StringBuilder sb = new StringBuilder();
        int i = 0;
        for (Map.Entry<String, BigDecimal> entry : dateMap.entrySet()) {
            if (i > 0) sb.append(", ");
            sb.append(entry.getKey()).append(": ₹").append(entry.getValue());
            i++;
        }
        dto.setSalesByDate(sb.toString());

        // Sales by customer summary
        Map<String, BigDecimal> customerMap = new LinkedHashMap<>();
        for (SalesOrder s : allSales) {
            String customerKey = s.getCustomer().getCustomerCode() + " - " + s.getCustomer().getCustomerName();
            BigDecimal current = customerMap.getOrDefault(customerKey, BigDecimal.ZERO);
            customerMap.put(customerKey, current.add(s.getTotalAmount()));
        }
        sb = new StringBuilder();
        i = 0;
        for (Map.Entry<String, BigDecimal> entry : customerMap.entrySet()) {
            if (i > 0) sb.append(", ");
            sb.append(entry.getKey()).append(": ₹").append(entry.getValue());
            i++;
        }
        dto.setSalesByCustomer(sb.toString());

        // Status summary
        Map<String, Long> statusMap = new LinkedHashMap<>();
        for (SalesOrder s : allSales) {
            String status = s.getOrderStatus().toString();
            statusMap.put(status, statusMap.getOrDefault(status, 0L) + 1);
        }
        sb = new StringBuilder();
        i = 0;
        for (Map.Entry<String, Long> entry : statusMap.entrySet()) {
            if (i > 0) sb.append(", ");
            sb.append(entry.getKey()).append("(").append(entry.getValue()).append(")");
            i++;
        }
        dto.setStatusSummary(sb.toString());

        return dto;
    }

    @Override
    public DashboardAccountingDTO getAccountingStats() {
        DashboardAccountingDTO dto = new DashboardAccountingDTO();

        // Use accounting report service for income/expenses
        BigDecimal totalIncome = accountingReportService.getIncomeSummary(null, null);
        BigDecimal totalExpenses = accountingReportService.getExpenseSummary(null, null);
        BigDecimal receivables = accountingReportService.getAccountsReceivable();
        BigDecimal payables = accountingReportService.getAccountsPayable();

        // Count posted journal entries
        long postedCount = journalEntryRepository.findByStatusOrderByTransactionDateDesc(JournalEntry.Status.POSTED).size();

        dto.setTotalIncome(totalIncome);
        dto.setTotalExpenses(totalExpenses);
        dto.setNetProfit(totalIncome.subtract(totalExpenses));
        dto.setCashBalance(BigDecimal.ZERO); // placeholder - needs account-specific query
        dto.setBankBalance(BigDecimal.ZERO); // placeholder - needs account-specific query
        dto.setReceivables(receivables);
        dto.setPayables(payables);
        dto.setPostedEntryCount(postedCount);

        return dto;
    }

    @Override
    public List<DashboardRecentActivityDTO> getRecentActivities() {
        List<DashboardRecentActivityDTO> activities = new ArrayList<>();

        // Farmer registrations - last 5
        List<Farmer> allFarmersSorted = new ArrayList<>(farmerRepository.findByActiveTrue());
        allFarmersSorted.sort((a, b) -> {
            if (a.getCreatedAt() == null && b.getCreatedAt() == null) return 0;
            if (a.getCreatedAt() == null) return 1;
            if (b.getCreatedAt() == null) return -1;
            return b.getCreatedAt().compareTo(a.getCreatedAt());
        });
        int count = 0;
        for (Farmer f : allFarmersSorted) {
            if (count >= 5) break;
            DashboardRecentActivityDTO act = new DashboardRecentActivityDTO();
            act.setActivityId("Farmer-" + f.getId());
            act.setDescription("Farmer registered: " + f.getFullName());
            act.setActivityType("farmer");
            act.setActivityDate(f.getCreatedAt());
            act.setReferenceCode(f.getFarmerCode());
            activities.add(act);
            count++;
        }

        // Procurement transactions - last 5
        List<Procurement> allProcurementsSorted = new ArrayList<>(procurementRepository.findByActiveTrue());
        allProcurementsSorted.sort((a, b) -> {
            if (a.getCreatedAt() == null && b.getCreatedAt() == null) return 0;
            if (a.getCreatedAt() == null) return 1;
            if (b.getCreatedAt() == null) return -1;
            return b.getCreatedAt().compareTo(a.getCreatedAt());
        });
        count = 0;
        for (Procurement p : allProcurementsSorted) {
            if (count >= 5) break;
            DashboardRecentActivityDTO act = new DashboardRecentActivityDTO();
            act.setActivityId("Procurement-" + p.getId());
            act.setDescription("Procurement: " + p.getProcurementCode());
            act.setActivityType("procurement");
            act.setActivityDate(p.getCreatedAt());
            act.setReferenceCode(p.getProcurementCode());
            activities.add(act);
            count++;
        }

        // Sales transactions - last 5
        List<SalesOrder> allSalesSorted = new ArrayList<>(salesOrderRepository.findByActiveTrue());
        allSalesSorted.sort((a, b) -> {
            if (a.getCreatedAt() == null && b.getCreatedAt() == null) return 0;
            if (a.getCreatedAt() == null) return 1;
            if (b.getCreatedAt() == null) return -1;
            return b.getCreatedAt().compareTo(a.getCreatedAt());
        });
        count = 0;
        for (SalesOrder s : allSalesSorted) {
            if (count >= 5) break;
            DashboardRecentActivityDTO act = new DashboardRecentActivityDTO();
            act.setActivityId("Sales-" + s.getId());
            act.setDescription("Sales order: " + s.getOrderNumber());
            act.setActivityType("sales");
            act.setActivityDate(s.getCreatedAt());
            act.setReferenceCode(s.getOrderNumber());
            activities.add(act);
            count++;
        }

        // Sort by most recent first
        activities.sort((a, b) -> b.getActivityDate().compareTo(a.getActivityDate()));

        // Return max 10 activities
        if (activities.size() > 10) {
            activities = activities.subList(0, 10);
        }

        return activities;
    }
}