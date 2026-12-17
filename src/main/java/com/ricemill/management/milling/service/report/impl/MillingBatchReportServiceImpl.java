package com.ricemill.management.milling.service.report.impl;

import com.ricemill.management.farmer.repository.FarmerRepository;
import com.ricemill.management.milling.dto.report.BatchWiseProductionDTO;
import com.ricemill.management.milling.dto.report.MillingBatchSummaryDTO;
import com.ricemill.management.milling.dto.report.MillingProductionSummaryDTO;
import com.ricemill.management.milling.entity.MillingBatch;
import com.ricemill.management.milling.repository.MillingBatchRepository;
import com.ricemill.management.milling.service.report.MillingBatchReportService;
import com.ricemill.management.common.exception.ResourceNotFoundException;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.List;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class MillingBatchReportServiceImpl implements MillingBatchReportService {

    private static final BigDecimal ZERO = BigDecimal.ZERO;
    private static final int WEIGHT_SCALE = 3;
    private static final int AMOUNT_SCALE = 2;

    private final MillingBatchRepository millingBatchRepository;
    private final FarmerRepository farmerRepository;

    @Override
    public MillingBatchSummaryDTO getMillingBatchSummary(Long batchId) {
        MillingBatch batch = millingBatchRepository.findByIdAndActiveTrue(batchId)
                .orElseThrow(() -> ResourceNotFoundException.of("MillingBatch", "id", batchId));
        String farmerName = batch.getFarmer() != null ? batch.getFarmer().getFullName() : null;
        return new MillingBatchSummaryDTO(batch, farmerName);
    }

    @Override
    public MillingProductionSummaryDTO getProductionSummary(LocalDate startDate, LocalDate endDate) {
        List<MillingBatch> batches;
        if (startDate != null && endDate != null) {
            batches = millingBatchRepository.findByMillingDateBetweenAndActiveTrue(startDate, endDate);
        } else {
            batches = millingBatchRepository.findByActiveTrue();
        }

        BigDecimal totalInputPaddyWeight = ZERO;
        BigDecimal totalHeadRiceWeight = ZERO;
        BigDecimal totalBrokenRiceWeight = ZERO;
        BigDecimal totalBranWeight = ZERO;
        BigDecimal totalHuskWeight = ZERO;
        BigDecimal totalOutputWeight = ZERO;
        BigDecimal totalProcessingLossWeight = ZERO;

        for (MillingBatch batch : batches) {
            totalInputPaddyWeight = totalInputPaddyWeight.add(batch.getInputPaddyWeight());
            totalHeadRiceWeight = totalHeadRiceWeight.add(batch.getHeadRiceWeight());
            totalBrokenRiceWeight = totalBrokenRiceWeight.add(batch.getBrokenRiceWeight());
            totalBranWeight = totalBranWeight.add(batch.getBranWeight());
            totalHuskWeight = totalHuskWeight.add(batch.getHuskWeight());
            totalOutputWeight = totalOutputWeight.add(batch.getTotalOutputWeight());
            totalProcessingLossWeight = totalProcessingLossWeight.add(batch.getProcessingLossWeight());
        }

        BigDecimal millingRecoveryPercentage = ZERO;
        if (totalInputPaddyWeight.compareTo(ZERO) > 0) {
            millingRecoveryPercentage = totalOutputWeight
                    .divide(totalInputPaddyWeight, 4, RoundingMode.HALF_UP)
                    .multiply(new BigDecimal(100))
                    .setScale(2, RoundingMode.HALF_UP);
        }

        return new MillingProductionSummaryDTO(
                totalInputPaddyWeight.setScale(WEIGHT_SCALE, RoundingMode.HALF_UP),
                totalHeadRiceWeight.setScale(WEIGHT_SCALE, RoundingMode.HALF_UP),
                totalBrokenRiceWeight.setScale(WEIGHT_SCALE, RoundingMode.HALF_UP),
                totalBranWeight.setScale(WEIGHT_SCALE, RoundingMode.HALF_UP),
                totalHuskWeight.setScale(WEIGHT_SCALE, RoundingMode.HALF_UP),
                totalOutputWeight.setScale(WEIGHT_SCALE, RoundingMode.HALF_UP),
                totalProcessingLossWeight.setScale(WEIGHT_SCALE, RoundingMode.HALF_UP),
                millingRecoveryPercentage,
                batches.size()
        );
    }

    @Override
    public List<BatchWiseProductionDTO> getBatchWiseProduction() {
        List<MillingBatch> batches = millingBatchRepository.findByActiveTrue();
        return batches.stream()
                .map(this::toBatchWiseProductionDTO)
                .collect(Collectors.toList());
    }

    @Override
    public List<BatchWiseProductionDTO> getBatchWiseProductionByFarmer(Long farmerId) {
        List<MillingBatch> batches = millingBatchRepository.findByFarmerIdAndActiveTrue(farmerId);
        return batches.stream()
                .map(this::toBatchWiseProductionDTO)
                .collect(Collectors.toList());
    }

    @Override
    public List<BatchWiseProductionDTO> getBatchWiseProductionByDateRange(LocalDate startDate, LocalDate endDate) {
        List<MillingBatch> batches = millingBatchRepository.findByMillingDateBetweenAndActiveTrue(startDate, endDate);
        return batches.stream()
                .map(this::toBatchWiseProductionDTO)
                .collect(Collectors.toList());
    }

    private BatchWiseProductionDTO toBatchWiseProductionDTO(MillingBatch batch) {
        String farmerName = batch.getFarmer() != null ? batch.getFarmer().getFullName() : null;
        String ownershipType = batch.getOwnershipType() != null ? batch.getOwnershipType().name() : null;
        return new BatchWiseProductionDTO(
                batch.getId(),
                batch.getBatchCode(),
                batch.getMillingDate(),
                batch.getPaddyVariety(),
                batch.getInputPaddyWeight(),
                batch.getHeadRiceWeight(),
                batch.getBrokenRiceWeight(),
                batch.getBranWeight(),
                batch.getHuskWeight(),
                batch.getTotalOutputWeight(),
                batch.getProcessingLossWeight(),
                batch.getMillingChargePerKg(),
                batch.getTotalMillingCharge(),
                farmerName,
                ownershipType
        );
    }
}