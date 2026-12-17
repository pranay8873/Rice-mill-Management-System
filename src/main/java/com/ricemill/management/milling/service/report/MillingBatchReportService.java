package com.ricemill.management.milling.service.report;

import com.ricemill.management.milling.dto.report.MillingBatchSummaryDTO;
import com.ricemill.management.milling.dto.report.MillingProductionSummaryDTO;
import com.ricemill.management.milling.dto.report.BatchWiseProductionDTO;
import com.ricemill.management.milling.entity.MillingBatch;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

/** Service for milling batch reports */
public interface MillingBatchReportService {

    /** Get milling batch summary by ID */
    MillingBatchSummaryDTO getMillingBatchSummary(Long batchId);

    /** Get production summary for all batches in date range */
    MillingProductionSummaryDTO getProductionSummary(LocalDate startDate, LocalDate endDate);

    /** Get batch-wise production list */
    List<BatchWiseProductionDTO> getBatchWiseProduction();

    /** Get batch-wise production by farmer */
    List<BatchWiseProductionDTO> getBatchWiseProductionByFarmer(Long farmerId);

    /** Get batch-wise production by date range */
    List<BatchWiseProductionDTO> getBatchWiseProductionByDateRange(LocalDate startDate, LocalDate endDate);
}