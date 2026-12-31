package com.ricemill.management.procurement.service.report.impl;

import com.ricemill.management.common.exception.ResourceNotFoundException;
import com.ricemill.management.farmer.entity.Farmer;
import com.ricemill.management.farmer.repository.FarmerRepository;
import com.ricemill.management.procurement.dto.report.FarmerProcurementReportDTO;
import com.ricemill.management.procurement.entity.Procurement;
import com.ricemill.management.procurement.repository.ProcurementRepository;
import com.ricemill.management.procurement.service.report.FarmerProcurementReportService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class FarmerProcurementReportServiceImpl implements FarmerProcurementReportService {

    private static final BigDecimal ZERO = BigDecimal.ZERO;
    private static final int WEIGHT_SCALE = 3;
    private static final int AMOUNT_SCALE = 2;

    private final ProcurementRepository procurementRepository;
    private final FarmerRepository farmerRepository;

    @Override
    public FarmerProcurementReportDTO getFarmerProcurementSummary(Long farmerId) {
        Farmer farmer = farmerRepository.findById(farmerId)
                .orElseThrow(() -> ResourceNotFoundException.of("Farmer", "id", farmerId));

        BigDecimal totalNetWeight = defaultZero(procurementRepository.sumNetWeightByFarmerId(farmerId));
        BigDecimal totalAmount = defaultZero(procurementRepository.sumTotalAmountByFarmerId(farmerId));
        BigDecimal totalPaidAmount = defaultZero(procurementRepository.sumPaidAmountByFarmerId(farmerId));
        long procurementCount = procurementRepository.countByFarmerIdAndActiveTrue(farmerId);

        BigDecimal balance = totalAmount.subtract(totalPaidAmount);
        String paymentStatus = derivePaymentStatus(procurementCount, totalPaidAmount, balance);

        return new FarmerProcurementReportDTO(
                farmerId,
                farmer.getFullName(),
                procurementCount,
                totalNetWeight.setScale(WEIGHT_SCALE, RoundingMode.HALF_UP),
                totalAmount.setScale(AMOUNT_SCALE, RoundingMode.HALF_UP),
                totalPaidAmount.setScale(AMOUNT_SCALE, RoundingMode.HALF_UP),
                balance.setScale(AMOUNT_SCALE, RoundingMode.HALF_UP),
                paymentStatus
        );
    }

    @Override
    public List<FarmerProcurementReportDTO> getProcurementsByDateRange(LocalDate startDate, LocalDate endDate) {
        if (startDate == null || endDate == null) {
            throw new IllegalArgumentException("Start date and end date must not be null");
        }
        if (startDate.isAfter(endDate)) {
            throw new IllegalArgumentException("Start date must not be after end date");
        }

        List<Procurement> procurements = procurementRepository.findByProcurementDateBetweenAndActiveTrue(startDate, endDate);
        Map<Long, FarmerAggregate> aggregated = new LinkedHashMap<>();

        for (Procurement p : procurements) {
            Farmer f = p.getFarmer();
            FarmerAggregate acc = aggregated.computeIfAbsent(
                    f.getId(),
                    id -> new FarmerAggregate(id, f.getFullName()));
            acc.procurementCount++;
            acc.totalNetWeight = acc.totalNetWeight.add(defaultZero(p.getNetWeight()));
            acc.totalAmount = acc.totalAmount.add(defaultZero(p.getTotalAmount()));
            acc.totalPaidAmount = acc.totalPaidAmount.add(defaultZero(p.getPaidAmount()));
        }

        return aggregated.values().stream()
                .map(acc -> {
                    BigDecimal balance = acc.totalAmount.subtract(acc.totalPaidAmount);
                    String status = derivePaymentStatus(acc.procurementCount, acc.totalPaidAmount, balance);
                    return new FarmerProcurementReportDTO(
                            acc.farmerId,
                            acc.farmerName,
                            acc.procurementCount,
                            acc.totalNetWeight.setScale(WEIGHT_SCALE, RoundingMode.HALF_UP),
                            acc.totalAmount.setScale(AMOUNT_SCALE, RoundingMode.HALF_UP),
                            acc.totalPaidAmount.setScale(AMOUNT_SCALE, RoundingMode.HALF_UP),
                            balance.setScale(AMOUNT_SCALE, RoundingMode.HALF_UP),
                            status
                    );
                })
                .collect(Collectors.toList());
    }

    @Override
    public List<FarmerProcurementReportDTO> getAllFarmerProcurementSummaries() {
        List<Farmer> farmers = farmerRepository.findAll();
        return farmers.stream()
                .map(f -> getFarmerProcurementSummary(f.getId()))
                .collect(Collectors.toList());
    }

    private BigDecimal defaultZero(BigDecimal value) {
        return value != null ? value : ZERO;
    }

    private String derivePaymentStatus(long procurementCount, BigDecimal totalPaidAmount, BigDecimal balance) {
        if (procurementCount == 0) {
            return "NO_TRANSACTIONS";
        }
        if (balance.compareTo(ZERO) <= 0) {
            return "PAID";
        }
        if (totalPaidAmount.compareTo(ZERO) > 0) {
            return "PARTIALLY_PAID";
        }
        return "UNPAID";
    }

    private static final class FarmerAggregate {
        private final Long farmerId;
        private final String farmerName;
        private long procurementCount;
        private BigDecimal totalNetWeight = ZERO;
        private BigDecimal totalAmount = ZERO;
        private BigDecimal totalPaidAmount = ZERO;

        private FarmerAggregate(Long farmerId, String farmerName) {
            this.farmerId = farmerId;
            this.farmerName = farmerName;
        }
    }
}