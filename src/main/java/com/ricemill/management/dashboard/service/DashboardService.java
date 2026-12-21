package com.ricemill.management.dashboard.service;

import com.ricemill.management.dashboard.dto.*;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

/** Service interface for dashboard calculations. */
public interface DashboardService {

    /** Get general overview statistics. */
    DashboardOverviewDTO getOverview(String startDate, String endDate);

    /** Get procurement statistics. */
    DashboardProcurementDTO getProcurementStats(String startDate, String endDate);

    /** Get milling statistics. */
    DashboardMillingDTO getMillingStats(String startDate, String endDate);

    /** Get inventory statistics. */
    DashboardInventoryDTO getInventoryStats(String startDate, String endDate);

    /** Get sales statistics. */
    DashboardSalesDTO getSalesStats(String startDate, String endDate);

    /** Get accounting statistics. */
    DashboardAccountingDTO getAccountingStats(String startDate, String endDate);

    /** Get recent activities. */
    List<DashboardRecentActivityDTO> getRecentActivities(String startDate, String endDate);
}