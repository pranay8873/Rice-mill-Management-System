package com.ricemill.management.milling.service;

import com.ricemill.management.milling.dto.request.MillingBatchRequestDTO;
import com.ricemill.management.milling.dto.response.FarmerMillingSummaryDTO;
import com.ricemill.management.milling.dto.response.MillingBatchResponseDTO;

import java.time.LocalDate;
import java.util.List;

/**
 * Business operations for paddy milling batches.
 */
public interface MillingBatchService {

    MillingBatchResponseDTO createMillingBatch(MillingBatchRequestDTO request);

    MillingBatchResponseDTO getMillingBatchById(Long id);

    List<MillingBatchResponseDTO> getAllMillingBatches();

    MillingBatchResponseDTO updateMillingBatch(Long id, MillingBatchRequestDTO request);

    MillingBatchResponseDTO deactivateMillingBatch(Long id);

    List<MillingBatchResponseDTO> getMillingBatchesByFarmer(Long farmerId);

    List<MillingBatchResponseDTO> getMillingBatchesByProcurement(Long procurementId);

    List<MillingBatchResponseDTO> getMillingBatchesBetweenDates(LocalDate startDate, LocalDate endDate);

    List<MillingBatchResponseDTO> searchByFarmerName(String farmerName);

    FarmerMillingSummaryDTO getFarmerMillingSummary(Long farmerId);
}
