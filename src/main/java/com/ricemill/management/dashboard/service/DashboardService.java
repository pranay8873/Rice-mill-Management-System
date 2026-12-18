package com.ricemill.management.dashboard.service;

import com.ricemill.management.dashboard.dto.*;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

/** Service interface for dashboard calculations. */
public interface DashboardService {

    /** Get general overview statistics. */
    DashboardOverviewDTO getOverview();

    /** Get procurement statistics. */
    DashboardProcurementDTO getProcurementStats();

    /** Get milling statistics. */
    DashboardMillingDTO getMillingStats();

    /** Get inventory statistics. */
    DashboardInventoryDTO getInventoryStats();

    /** Get sales statistics. */
    DashboardSalesDTO getSalesStats();

    /** Get accounting statistics. */
    DashboardAccountingDTO getAccountingStats();

    /** Get recent activities. */
    List<DashboardRecentActivityDTO> getRecentActivities();
}