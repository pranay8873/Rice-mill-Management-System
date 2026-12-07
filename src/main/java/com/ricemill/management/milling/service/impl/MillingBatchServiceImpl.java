package com.ricemill.management.milling.service.impl;

import com.ricemill.management.common.exception.ResourceNotFoundException;
import com.ricemill.management.farmer.entity.Farmer;
import com.ricemill.management.farmer.repository.FarmerRepository;
import com.ricemill.management.milling.dto.request.MillingBatchRequestDTO;
import com.ricemill.management.milling.dto.response.FarmerMillingSummaryDTO;
import com.ricemill.management.milling.dto.response.MillingBatchResponseDTO;
import com.ricemill.management.milling.entity.MillingBatch;
import com.ricemill.management.milling.enums.MillingType;
import com.ricemill.management.milling.enums.OwnershipType;
import com.ricemill.management.milling.mapper.MillingBatchMapper;
import com.ricemill.management.milling.repository.MillingBatchRepository;
import com.ricemill.management.milling.service.MillingBatchService;
import com.ricemill.management.procurement.entity.Procurement;
import com.ricemill.management.procurement.enums.PaymentStatus;
import com.ricemill.management.procurement.repository.ProcurementRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.List;

/**
 * Business rules for paddy milling.
 *
 * <p>All derived values are calculated here, inside the transaction, so a persisted batch is
 * always internally consistent. The service also enforces the two rules that cannot be expressed
 * by Bean Validation:</p>
 *
 * <ul>
 *     <li>ownership separation – direct procurement milling produces mill-owned output, custom
 *     milling produces farmer-owned output and must not reference a procurement;</li>
 *     <li>weight conservation – the paddy processed against a procurement can never exceed the
 *     net weight that procurement delivered, even when several batches share it.</li>
 * </ul>
 *
 * <p>Direct procurement writes load the procurement with a pessimistic write lock, so two
 * concurrent batches cannot both read the same remaining weight and over-process the paddy.</p>
 */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class MillingBatchServiceImpl implements MillingBatchService {

    private static final String MILLING_RESOURCE = "MillingBatch";
    private static final String FARMER_RESOURCE = "Farmer";
    private static final String PROCUREMENT_RESOURCE = "Procurement";
    private static final String CODE_PREFIX = "MILL";
    private static final int WEIGHT_SCALE = 3;
    private static final int AMOUNT_SCALE = 2;

    private final MillingBatchRepository millingBatchRepository;
    private final ProcurementRepository procurementRepository;
    private final FarmerRepository farmerRepository;
    private final MillingBatchMapper millingBatchMapper;

    @Override
    @Transactional
    public MillingBatchResponseDTO createMillingBatch(MillingBatchRequestDTO request) {
        Farmer farmer = findActiveFarmer(request.getFarmerId());
        MillingType millingType = requireMillingType(request.getMillingType());
        Procurement procurement = resolveProcurement(request.getProcurementId(), farmer, millingType);

        MillingBatch batch = millingBatchMapper.toEntity(request);
        batch.setMillingType(millingType);
        batch.setFarmer(farmer);
        batch.setProcurement(procurement);

        applyCalculations(batch, procurement, null, null);

        batch.setBatchCode(generateBatchCode(request.getMillingDate().getYear()));
        return millingBatchMapper.toResponse(millingBatchRepository.save(batch));
    }

    @Override
    public MillingBatchResponseDTO getMillingBatchById(Long id) {
        return millingBatchMapper.toResponse(findMillingBatchById(id));
    }

    @Override
    public List<MillingBatchResponseDTO> getAllMillingBatches() {
        return millingBatchRepository.findByActiveTrue().stream()
                .map(millingBatchMapper::toResponse)
                .toList();
    }

    @Override
    @Transactional
    public MillingBatchResponseDTO updateMillingBatch(Long id, MillingBatchRequestDTO request) {
        MillingBatch batch = findMillingBatchById(id);
        Farmer farmer = findActiveFarmer(request.getFarmerId());
        MillingType millingType = requireMillingType(request.getMillingType());
        Procurement procurement = resolveProcurement(request.getProcurementId(), farmer, millingType);

        // Captured before mapping replaces them: the weight this batch already contributes to
        // the procurement must not count against its own new weight.
        Long previousProcurementId = batch.getProcurement() == null ? null : batch.getProcurement().getId();
        BigDecimal previousInputWeight = batch.getInputPaddyWeight();

        millingBatchMapper.updateEntity(request, batch);
        batch.setMillingType(millingType);
        batch.setFarmer(farmer);
        batch.setProcurement(procurement);

        // Recalculation keeps the derived columns in step with the new weights, charge and payment.
        applyCalculations(batch, procurement, previousProcurementId, previousInputWeight);

        // Flush so @PreUpdate refreshes updatedAt before it is mapped into the response.
        return millingBatchMapper.toResponse(millingBatchRepository.saveAndFlush(batch));
    }

    @Override
    @Transactional
    public MillingBatchResponseDTO deactivateMillingBatch(Long id) {
        MillingBatch batch = findMillingBatchById(id);
        batch.setActive(false);

        return millingBatchMapper.toResponse(millingBatchRepository.saveAndFlush(batch));
    }

    @Override
    public List<MillingBatchResponseDTO> getMillingBatchesByFarmer(Long farmerId) {
        if (!farmerRepository.existsById(farmerId)) {
            throw ResourceNotFoundException.of(FARMER_RESOURCE, "id", farmerId);
        }

        return millingBatchRepository.findByFarmerIdAndActiveTrue(farmerId).stream()
                .map(millingBatchMapper::toResponse)
                .toList();
    }

    @Override
    public List<MillingBatchResponseDTO> getMillingBatchesByProcurement(Long procurementId) {
        if (!procurementRepository.existsById(procurementId)) {
            throw ResourceNotFoundException.of(PROCUREMENT_RESOURCE, "id", procurementId);
        }

        return millingBatchRepository.findByProcurementIdAndActiveTrue(procurementId).stream()
                .map(millingBatchMapper::toResponse)
                .toList();
    }

    @Override
    public List<MillingBatchResponseDTO> getMillingBatchesBetweenDates(LocalDate startDate, LocalDate endDate) {
        if (startDate == null || endDate == null) {
            throw new IllegalArgumentException("Both startDate and endDate are required");
        }
        if (startDate.isAfter(endDate)) {
            throw new IllegalArgumentException("startDate must not be after endDate");
        }

        return millingBatchRepository.findByMillingDateBetweenAndActiveTrue(startDate, endDate).stream()
                .map(millingBatchMapper::toResponse)
                .toList();
    }

    @Override
    public List<MillingBatchResponseDTO> searchByFarmerName(String farmerName) {
        if (farmerName == null || farmerName.isBlank()) {
            throw new IllegalArgumentException("Search farmer name must not be blank");
        }

        return millingBatchRepository
                .findByFarmerFullNameContainingIgnoreCaseAndActiveTrue(farmerName.trim()).stream()
                .map(millingBatchMapper::toResponse)
                .toList();
    }

    @Override
    public FarmerMillingSummaryDTO getFarmerMillingSummary(Long farmerId) {
        Farmer farmer = farmerRepository.findById(farmerId)
                .orElseThrow(() -> ResourceNotFoundException.of(FARMER_RESOURCE, "id", farmerId));

        BigDecimal totalCharge = defaultZero(millingBatchRepository.sumTotalMillingChargeByFarmerId(farmerId));
        BigDecimal totalPaid = defaultZero(millingBatchRepository.sumPaidAmountByFarmerId(farmerId));

        return new FarmerMillingSummaryDTO(
                farmer.getId(),
                farmer.getFullName(),
                millingBatchRepository.countByFarmerIdAndActiveTrue(farmerId),
                defaultZero(millingBatchRepository.sumInputPaddyWeightByFarmerId(farmerId))
                        .setScale(WEIGHT_SCALE, RoundingMode.HALF_UP),
                defaultZero(millingBatchRepository.sumTotalOutputWeightByFarmerId(farmerId))
                        .setScale(WEIGHT_SCALE, RoundingMode.HALF_UP),
                totalCharge.setScale(AMOUNT_SCALE, RoundingMode.HALF_UP),
                totalPaid.setScale(AMOUNT_SCALE, RoundingMode.HALF_UP),
                totalCharge.subtract(totalPaid).setScale(AMOUNT_SCALE, RoundingMode.HALF_UP)
        );
    }

    /**
     * Resolves the procurement referenced by a request and enforces the ownership separation
     * rule. Direct procurement requires an active procurement owned by the same farmer; custom
     * milling must not reference any procurement at all.
     */
    private Procurement resolveProcurement(Long procurementId, Farmer farmer, MillingType millingType) {
        if (millingType == MillingType.CUSTOM_MILLING) {
            if (procurementId != null) {
                throw new IllegalArgumentException(
                        "Procurement id must not be provided for custom milling");
            }
            return null;
        }

        if (procurementId == null) {
            throw new IllegalArgumentException(
                    "Procurement id is required for direct procurement milling");
        }

        // Row lock: concurrent batches against the same procurement are serialised so the
        // remaining-weight check below cannot be bypassed by interleaved transactions.
        Procurement procurement = procurementRepository.findByIdAndActiveTrueForUpdate(procurementId)
                .orElseThrow(() -> ResourceNotFoundException.of(PROCUREMENT_RESOURCE, "id", procurementId));

        if (procurement.getFarmer() == null
                || !procurement.getFarmer().getId().equals(farmer.getId())) {
            throw new IllegalArgumentException(
                    "Procurement '%s' does not belong to farmer '%s'"
                            .formatted(procurement.getProcurementCode(), farmer.getId()));
        }
        return procurement;
    }

    /**
     * Validates every business rule and fills in the derived columns.
     *
     * <p>{@code previousProcurementId}/{@code previousInputWeight} describe the batch being
     * updated (both null on create). Its previous weight is excluded when checking the remaining
     * procurement weight, otherwise updating a batch without changing its weight would appear to
     * over-process the procurement.</p>
     */
    private void applyCalculations(MillingBatch batch, Procurement procurement,
                                   Long previousProcurementId, BigDecimal previousInputWeight) {
        LocalDate millingDate = batch.getMillingDate();
        if (millingDate == null) {
            throw new IllegalArgumentException("Milling date is required");
        }
        if (batch.getPaddyVariety() == null || batch.getPaddyVariety().isBlank()) {
            throw new IllegalArgumentException("Paddy variety is required");
        }

        // Normalise the weight up front so validation messages and stored values agree.
        BigDecimal inputWeight = require(batch.getInputPaddyWeight(), "Input paddy weight")
                .setScale(WEIGHT_SCALE, RoundingMode.HALF_UP);
        BigDecimal headRice = defaultZero(batch.getHeadRiceWeight());
        BigDecimal brokenRice = defaultZero(batch.getBrokenRiceWeight());
        BigDecimal bran = defaultZero(batch.getBranWeight());
        BigDecimal husk = defaultZero(batch.getHuskWeight());
        BigDecimal chargePerKg = defaultZero(batch.getMillingChargePerKg());
        BigDecimal paidAmount = defaultZero(batch.getPaidAmount());

        if (inputWeight.compareTo(BigDecimal.ZERO) <= 0) {
            throw new IllegalArgumentException("Input paddy weight must be greater than zero");
        }
        requireNonNegative(headRice, "Head rice weight");
        requireNonNegative(brokenRice, "Broken rice weight");
        requireNonNegative(bran, "Bran weight");
        requireNonNegative(husk, "Husk weight");
        requireNonNegative(chargePerKg, "Milling charge per kg");
        requireNonNegative(paidAmount, "Paid amount");

        BigDecimal totalOutput = headRice.add(brokenRice).add(bran).add(husk)
                .setScale(WEIGHT_SCALE, RoundingMode.HALF_UP);
        BigDecimal processingLoss = inputWeight.subtract(totalOutput)
                .setScale(WEIGHT_SCALE, RoundingMode.HALF_UP);

        if (processingLoss.compareTo(BigDecimal.ZERO) < 0) {
            throw new IllegalArgumentException(
                    "Total output weight (%s) cannot exceed input paddy weight (%s)"
                            .formatted(totalOutput, inputWeight));
        }

        BigDecimal totalCharge = inputWeight.multiply(chargePerKg)
                .setScale(AMOUNT_SCALE, RoundingMode.HALF_UP);
        paidAmount = paidAmount.setScale(AMOUNT_SCALE, RoundingMode.HALF_UP);

        if (paidAmount.compareTo(totalCharge) > 0) {
            throw new IllegalArgumentException(
                    "Paid amount (%s) cannot exceed total milling charge (%s)"
                            .formatted(paidAmount, totalCharge));
        }

        if (procurement != null) {
            BigDecimal alreadyProcessed = defaultZero(
                    millingBatchRepository.sumInputPaddyWeightByProcurementId(procurement.getId()));

            if (previousProcurementId != null && previousProcurementId.equals(procurement.getId())) {
                alreadyProcessed = alreadyProcessed.subtract(defaultZero(previousInputWeight));
            }

            BigDecimal remaining = defaultZero(procurement.getNetWeight()).subtract(alreadyProcessed);
            if (remaining.compareTo(BigDecimal.ZERO) < 0) {
                remaining = BigDecimal.ZERO;
            }
            remaining = remaining.setScale(WEIGHT_SCALE, RoundingMode.HALF_UP);

            if (inputWeight.compareTo(remaining) > 0) {
                throw new IllegalArgumentException(
                        "Input paddy weight (%s) exceeds remaining procurement weight (%s)"
                                .formatted(inputWeight, remaining));
            }
        }

        batch.setInputPaddyWeight(inputWeight.setScale(WEIGHT_SCALE, RoundingMode.HALF_UP));
        batch.setHeadRiceWeight(headRice.setScale(WEIGHT_SCALE, RoundingMode.HALF_UP));
        batch.setBrokenRiceWeight(brokenRice.setScale(WEIGHT_SCALE, RoundingMode.HALF_UP));
        batch.setBranWeight(bran.setScale(WEIGHT_SCALE, RoundingMode.HALF_UP));
        batch.setHuskWeight(husk.setScale(WEIGHT_SCALE, RoundingMode.HALF_UP));
        batch.setTotalOutputWeight(totalOutput);
        batch.setProcessingLossWeight(processingLoss);
        batch.setMillingChargePerKg(chargePerKg.setScale(AMOUNT_SCALE, RoundingMode.HALF_UP));
        batch.setTotalMillingCharge(totalCharge);
        batch.setPaidAmount(paidAmount);
        batch.setBalanceAmount(totalCharge.subtract(paidAmount).setScale(AMOUNT_SCALE, RoundingMode.HALF_UP));
        batch.setPaymentStatus(resolvePaymentStatus(paidAmount, totalCharge));
        batch.setOwnershipType(resolveOwnership(batch.getMillingType()));
    }

    /**
     * A batch with nothing outstanding is {@code PAID}, including a zero-charge direct
     * procurement batch where no fee was ever due.
     */
    private PaymentStatus resolvePaymentStatus(BigDecimal paidAmount, BigDecimal totalCharge) {
        if (totalCharge.compareTo(BigDecimal.ZERO) == 0) {
            return PaymentStatus.PAID;
        }
        if (paidAmount.compareTo(BigDecimal.ZERO) == 0) {
            return PaymentStatus.UNPAID;
        }
        if (paidAmount.compareTo(totalCharge) < 0) {
            return PaymentStatus.PARTIALLY_PAID;
        }
        return PaymentStatus.PAID;
    }

    private OwnershipType resolveOwnership(MillingType millingType) {
        return millingType == MillingType.DIRECT_PROCUREMENT
                ? OwnershipType.MILL_OWNED
                : OwnershipType.FARMER_OWNED;
    }

    private MillingBatch findMillingBatchById(Long id) {
        return millingBatchRepository.findByIdAndActiveTrue(id)
                .orElseThrow(() -> ResourceNotFoundException.of(MILLING_RESOURCE, "id", id));
    }

    private Farmer findActiveFarmer(Long farmerId) {
        if (farmerId == null) {
            throw new IllegalArgumentException("Farmer id is required");
        }

        Farmer farmer = farmerRepository.findById(farmerId)
                .orElseThrow(() -> ResourceNotFoundException.of(FARMER_RESOURCE, "id", farmerId));

        if (!Boolean.TRUE.equals(farmer.getActive())) {
            throw new ResourceNotFoundException(
                    "Farmer with id '%s' is inactive and cannot be used for milling".formatted(farmerId));
        }
        return farmer;
    }

    private MillingType requireMillingType(MillingType millingType) {
        if (millingType == null) {
            throw new IllegalArgumentException("Milling type is required");
        }
        return millingType;
    }

    /**
     * Produces the next sequential code for the milling year, e.g. {@code MILL-2026-0003}.
     * Soft-deleted rows keep their codes, so the maximum existing suffix is used rather than a
     * count; the unique database constraint remains the final guarantee.
     */
    private String generateBatchCode(int year) {
        String prefix = "%s-%d-".formatted(CODE_PREFIX, year);

        long sequence = millingBatchRepository
                .findTopByBatchCodeStartingWithOrderByBatchCodeDesc(prefix)
                .map(batch -> parseSequence(batch.getBatchCode(), prefix) + 1)
                .orElse(1L);

        String candidate = "%s%04d".formatted(prefix, sequence);
        while (millingBatchRepository.findByBatchCode(candidate).isPresent()) {
            sequence++;
            candidate = "%s%04d".formatted(prefix, sequence);
        }
        return candidate;
    }

    private long parseSequence(String batchCode, String prefix) {
        try {
            return Long.parseLong(batchCode.substring(prefix.length()));
        } catch (NumberFormatException ex) {
            return 0L;
        }
    }

    private void requireNonNegative(BigDecimal value, String fieldName) {
        if (value.compareTo(BigDecimal.ZERO) < 0) {
            throw new IllegalArgumentException(fieldName + " must be greater than or equal to zero");
        }
    }

    private BigDecimal require(BigDecimal value, String fieldName) {
        if (value == null) {
            throw new IllegalArgumentException(fieldName + " is required");
        }
        return value;
    }

    private BigDecimal defaultZero(BigDecimal value) {
        return value == null ? BigDecimal.ZERO : value;
    }
}
