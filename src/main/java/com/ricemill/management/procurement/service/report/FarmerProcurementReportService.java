package com.ricemill.management.procurement.service.report;

import com.ricemill.management.procurement.dto.report.FarmerProcurementReportDTO;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

/** Service for farmer procurement reports */
public interface FarmerProcurementReportService {

    /** Get procurement summary for a specific farmer */
    FarmerProcurementReportDTO getFarmerProcurementSummary(Long farmerId);

    /** Get procurement summary by date range */
    List<FarmerProcurementReportDTO> getProcurementsByDateRange(LocalDate startDate, LocalDate endDate);

    /** Get all farmer procurement summaries */
    List<FarmerProcurementReportDTO> getAllFarmerProcurementSummaries();
}