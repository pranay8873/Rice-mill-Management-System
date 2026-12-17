package com.ricemill.management.inventory.service.report;

import com.ricemill.management.inventory.dto.response.InventoryItemResponseDTO;
import com.ricemill.management.inventory.dto.report.InventorySummaryDTO;
import com.ricemill.management.inventory.dto.report.InventoryMovementDTO;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

/** Service for inventory reports */
public interface InventoryReportService {

    /** Get inventory summary */
    InventorySummaryDTO getInventorySummary();

    /** Get low stock items */
    List<InventoryItemResponseDTO> getLowStockItems();

    /** Get inventory movements by date range */
    List<InventoryMovementDTO> getInventoryMovementsByDateRange(LocalDateTime startDate, LocalDateTime endDate);

    /** Get stock-in summary */
    BigDecimal getStockInSummary(LocalDateTime startDate, LocalDateTime endDate);

    /** Get stock-out summary */
    BigDecimal getStockOutSummary(LocalDateTime startDate, LocalDateTime endDate);
}