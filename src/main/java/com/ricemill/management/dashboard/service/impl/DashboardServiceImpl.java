package com.ricemill.management.dashboard.service.impl;

import com.ricemill.management.accounting.entity.JournalEntry;
import com.ricemill.management.accounting.entity.Account;
import com.ricemill.management.accounting.enums.AccountType;
import com.ricemill.management.accounting.repository.AccountRepository;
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
import com.ricemill.management.procurement.entity.Procurement;
import com.ricemill.management.procurement.repository.ProcurementRepository;
import com.ricemill.management.sales.entity.SalesOrder;
import com.ricemill.management.sales.enums.SalesOrderStatus;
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
    private final AccountRepository accountRepository;

    public DashboardServiceImpl(FarmerRepository farmerRepository,
                                ProcurementRepository procurementRepository,
                                SalesOrderRepository salesOrderRepository,
                                JournalEntryRepository journalEntryRepository,
                                InventoryItemRepository inventoryItemRepository,
                                MillingBatchRepository millingBatchRepository,
                                AccountingReportService accountingReportService,
                                AccountRepository accountRepository) {
        this.farmerRepository = farmerRepository;
        this.procurementRepository = procurementRepository;
        this.salesOrderRepository = salesOrderRepository;
        this.journalEntryRepository = journalEntryRepository;
        this.inventoryItemRepository = inventoryItemRepository;
        this.millingBatchRepository = millingBatchRepository;
        this.accountingReportService = accountingReportService;
        this.accountRepository = accountRepository;
    }

    private LocalDate parseDate(String dateStr) {
        return dateStr != null ? LocalDate.parse(dateStr) : null;
    }

    private boolean inRange(LocalDate date, LocalDate start, LocalDate end) {
        if (date == null) return true;
        if (start != null && date.isBefore(start)) return false;
        if (end != null && date.isAfter(end)) return false;
        return true;
    }

    @Override
    public DashboardOverviewDTO getOverview(String startDate, String endDate) {
        DashboardOverviewDTO dto = new DashboardOverviewDTO();
        LocalDate start = parseDate(startDate);
        LocalDate end = parseDate(endDate);

        // Farmers (total includes inactive farmers; active reflects active subset)
        List<Farmer> allFarmers = farmerRepository.findAll().stream()
                .filter(f -> inRange(f.getCreatedAt() != null ? f.getCreatedAt().toLocalDate() : null, start, end))
                .collect(Collectors.toList());
        long activeFarmersCount = allFarmers.stream()
                .filter(f -> Boolean.TRUE.equals(f.getActive()))
                .count();
        dto.setTotalFarmers((long) allFarmers.size());
        dto.setActiveFarmers(activeFarmersCount);

        // Procurement
        List<Procurement> allProcurements = procurementRepository.findByActiveTrue().stream()
                .filter(p -> inRange(p.getProcurementDate(), start, end))
                .collect(Collectors.toList());
        dto.setTotalProcurements((long) allProcurements.size());
        BigDecimal totalQty = BigDecimal.ZERO;
        BigDecimal totalValue = BigDecimal.ZERO;
        for (Procurement p : allProcurements) {
            totalQty = totalQty.add(p.getNetWeight());
            totalValue = totalValue.add(p.getTotalAmount());
        }
        dto.setTotalProcurementQuantity(totalQty);
        dto.setTotalProcurementValue(totalValue);

        // Customers & Sales - exclude DRAFT and CANCELLED orders from revenue and customer aggregates
        List<SalesOrder> recognizedSales = salesOrderRepository.findByActiveTrue().stream()
                .filter(s -> inRange(s.getOrderDate(), start, end))
                .filter(s -> isRecognizedSale(s.getOrderStatus()))
                .collect(Collectors.toList());
        Set<Long> customerIds = new HashSet<>();
        for (SalesOrder s : recognizedSales) {
            customerIds.add(s.getCustomer().getId());
        }
        dto.setTotalCustomers((long) customerIds.size());

        // Sales
        dto.setTotalSales((long) recognizedSales.size());
        BigDecimal totalRevenue = BigDecimal.ZERO;
        for (SalesOrder s : recognizedSales) {
            totalRevenue = totalRevenue.add(s.getTotalAmount());
        }
        dto.setTotalSalesRevenue(totalRevenue);

        // Inventory
        List<InventoryItem> allItems = inventoryItemRepository.findByActiveTrue().stream()
                .filter(i -> inRange(i.getCreatedAt() != null ? i.getCreatedAt().toLocalDate() : null, start, end))
                .collect(Collectors.toList());
        dto.setTotalInventoryItems((long) allItems.size());
        BigDecimal totalStock = BigDecimal.ZERO;
        for (InventoryItem item : allItems) {
            totalStock = totalStock.add(item.getCurrentStock());
        }
        dto.setTotalAvailableStock(totalStock);

        // Milling
        List<MillingBatch> allBatches = millingBatchRepository.findByActiveTrue().stream()
                .filter(b -> inRange(b.getMillingDate(), start, end))
                .collect(Collectors.toList());
        dto.setTotalMillingRecords((long) allBatches.size());
        BigDecimal totalPaddy = BigDecimal.ZERO;
        for (MillingBatch batch : allBatches) {
            totalPaddy = totalPaddy.add(batch.getInputPaddyWeight());
        }
        dto.setTotalMillingQuantity(totalPaddy);

        return dto;
    }

    @Override
    public DashboardProcurementDTO getProcurementStats(String startDate, String endDate) {
        DashboardProcurementDTO dto = new DashboardProcurementDTO();
        LocalDate start = parseDate(startDate);
        LocalDate end = parseDate(endDate);

        List<Procurement> allProcurements = procurementRepository.findByActiveTrue().stream()
                .filter(p -> inRange(p.getProcurementDate(), start, end))
                .collect(Collectors.toList());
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
    public DashboardMillingDTO getMillingStats(String startDate, String endDate) {
        DashboardMillingDTO dto = new DashboardMillingDTO();
        LocalDate start = parseDate(startDate);
        LocalDate end = parseDate(endDate);

        List<MillingBatch> allBatches = millingBatchRepository.findByActiveTrue().stream()
                .filter(b -> inRange(b.getMillingDate(), start, end))
                .collect(Collectors.toList());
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
    public DashboardInventoryDTO getInventoryStats(String startDate, String endDate) {
        DashboardInventoryDTO dto = new DashboardInventoryDTO();
        LocalDate start = parseDate(startDate);
        LocalDate end = parseDate(endDate);

        List<InventoryItem> allItems = inventoryItemRepository.findByActiveTrue().stream()
                .filter(i -> inRange(i.getCreatedAt() != null ? i.getCreatedAt().toLocalDate() : null, start, end))
                .collect(Collectors.toList());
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
    public DashboardSalesDTO getSalesStats(String startDate, String endDate) {
        DashboardSalesDTO dto = new DashboardSalesDTO();
        LocalDate start = parseDate(startDate);
        LocalDate end = parseDate(endDate);

        List<SalesOrder> allSales = salesOrderRepository.findByActiveTrue().stream()
                .filter(s -> inRange(s.getOrderDate(), start, end))
                .collect(Collectors.toList());
        // Exclude DRAFT and CANCELLED orders from financial/revenue aggregates; keep them in statusSummary.
        List<SalesOrder> recognizedSales = allSales.stream()
                .filter(s -> isRecognizedSale(s.getOrderStatus()))
                .collect(Collectors.toList());
        dto.setTotalSalesCount((long) recognizedSales.size());

        BigDecimal totalAmount = BigDecimal.ZERO;
        BigDecimal totalReceived = BigDecimal.ZERO;

        for (SalesOrder s : recognizedSales) {
            totalAmount = totalAmount.add(s.getTotalAmount());
            totalReceived = totalReceived.add(s.getPaidAmount());
        }

        dto.setTotalSalesAmount(totalAmount);
        dto.setTotalAmountReceived(totalReceived);
        dto.setTotalOutstandingPayments(totalAmount.subtract(totalReceived));

        // Sales by date summary
        Map<String, BigDecimal> dateMap = new LinkedHashMap<>();
        for (SalesOrder s : recognizedSales) {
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
        for (SalesOrder s : recognizedSales) {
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
    public DashboardAccountingDTO getAccountingStats(String startDate, String endDate) {
        DashboardAccountingDTO dto = new DashboardAccountingDTO();
        LocalDate start = parseDate(startDate);
        LocalDate end = parseDate(endDate);
        LocalDateTime startDateTime = start != null ? start.atStartOfDay() : null;
        LocalDateTime endDateTime = end != null ? end.atTime(23, 59, 59) : null;

        // Use accounting report service for income/expenses
        BigDecimal totalIncome = accountingReportService.getIncomeSummary(startDateTime, endDateTime);
        BigDecimal totalExpenses = accountingReportService.getExpenseSummary(startDateTime, endDateTime);
        BigDecimal receivables = accountingReportService.getAccountsReceivable();
        BigDecimal payables = accountingReportService.getAccountsPayable();

        // Count posted journal entries (filter by transaction date in memory to handle
        // single-date and missing-date cases consistently with LocalDateTime boundaries)
        long postedCount;
        List<JournalEntry> postedEntries = journalEntryRepository.findByStatusOrderByTransactionDateDesc(JournalEntry.Status.POSTED);
        if (start != null || end != null) {
            postedCount = postedEntries.stream()
                    .filter(e -> inRange(e.getTransactionDate() != null ? e.getTransactionDate().toLocalDate() : null, start, end))
                    .count();
        } else {
            postedCount = postedEntries.size();
        }

        dto.setTotalIncome(totalIncome);
        dto.setTotalExpenses(totalExpenses);
        dto.setNetProfit(totalIncome.subtract(totalExpenses));
        // Calculate cash and bank balances from active accounts
        List<Account> accounts = accountRepository.findByIsActiveTrueOrderByAccountCodeAsc();
        BigDecimal cashBalance = BigDecimal.ZERO;
        BigDecimal bankBalance = BigDecimal.ZERO;
        for (Account account : accounts) {
            if (account.getAccountType() == AccountType.ASSET) {
                BigDecimal balance = account.getCurrentBalance() != null ? account.getCurrentBalance() : BigDecimal.ZERO;
                String name = account.getAccountName() != null ? account.getAccountName().toLowerCase() : "";
                String code = account.getAccountCode() != null ? account.getAccountCode().toLowerCase() : "";
                if (name.contains("cash") || code.contains("cash")) {
                    cashBalance = cashBalance.add(balance);
                } else if (name.contains("bank") || code.contains("bank")) {
                    bankBalance = bankBalance.add(balance);
                }
            }
        }
        dto.setCashBalance(cashBalance);
        dto.setBankBalance(bankBalance);
        dto.setReceivables(receivables);
        dto.setPayables(payables);
        dto.setPostedEntryCount(postedCount);

        return dto;
    }

    @Override
    public List<DashboardRecentActivityDTO> getRecentActivities(String startDate, String endDate) {
        List<DashboardRecentActivityDTO> activities = new ArrayList<>();
        LocalDate start = parseDate(startDate);
        LocalDate end = parseDate(endDate);

        // Farmer registrations - last 5
        List<Farmer> allFarmersSorted = new ArrayList<>(farmerRepository.findByActiveTrue().stream()
                .filter(f -> inRange(f.getCreatedAt() != null ? f.getCreatedAt().toLocalDate() : null, start, end))
                .collect(Collectors.toList()));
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
        List<Procurement> allProcurementsSorted = new ArrayList<>(procurementRepository.findByActiveTrue().stream()
                .filter(p -> inRange(p.getProcurementDate(), start, end))
                .collect(Collectors.toList()));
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
        List<SalesOrder> allSalesSorted = new ArrayList<>(salesOrderRepository.findByActiveTrue().stream()
                .filter(s -> inRange(s.getOrderDate(), start, end))
                .collect(Collectors.toList()));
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

        // Sort by most recent first (null-safe)
        activities.sort(Comparator.comparing(
                DashboardRecentActivityDTO::getActivityDate,
                Comparator.nullsLast(Comparator.reverseOrder())));

        // Return max 10 activities
        if (activities.size() > 10) {
            activities = activities.subList(0, 10);
        }

        return activities;
    }

    private boolean isRecognizedSale(SalesOrderStatus status) {
        return status != null
                && status != SalesOrderStatus.DRAFT
                && status != SalesOrderStatus.CANCELLED;
    }
}