package com.ricemill.management.sales.service.report;

import com.ricemill.management.sales.dto.report.SalesSummaryDTO;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

/** Service for sales reports */
public interface SalesReportService {

    /** Get sales summary */
    SalesSummaryDTO getSalesSummary();

    /** Get sales summary by date range */
    SalesSummaryDTO getSalesSummaryByDateRange(LocalDate startDate, LocalDate endDate);

    /** Get outstanding orders */
    List<Object[]> getOutstandingOrders();

    /** Get paid, partially paid and unpaid orders */
    List<Object[]> getOrderPaymentStatus();
}