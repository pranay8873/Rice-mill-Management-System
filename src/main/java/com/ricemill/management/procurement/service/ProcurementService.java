package com.ricemill.management.procurement.service;

import com.ricemill.management.procurement.dto.request.ProcurementRequestDTO;
import com.ricemill.management.procurement.dto.response.FarmerProcurementSummaryDTO;
import com.ricemill.management.procurement.dto.response.ProcurementResponseDTO;

import java.time.LocalDate;
import java.util.List;

/**
 * Business operations for paddy procurement.
 */
public interface ProcurementService {

    ProcurementResponseDTO createProcurement(ProcurementRequestDTO request);

    ProcurementResponseDTO getProcurementById(Long id);

    List<ProcurementResponseDTO> getAllProcurements();

    ProcurementResponseDTO updateProcurement(Long id, ProcurementRequestDTO request);

    ProcurementResponseDTO deactivateProcurement(Long id);

    List<ProcurementResponseDTO> getProcurementsByFarmer(Long farmerId);

    List<ProcurementResponseDTO> getProcurementsBetweenDates(LocalDate startDate, LocalDate endDate);

    List<ProcurementResponseDTO> searchByFarmerName(String farmerName);

    FarmerProcurementSummaryDTO getFarmerProcurementSummary(Long farmerId);
}
