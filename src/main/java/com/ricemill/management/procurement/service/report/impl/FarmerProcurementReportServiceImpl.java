package com.ricemill.management.procurement.service.report.impl;

import com.ricemill.management.farmer.entity.Farmer;
import com.ricemill.management.farmer.repository.FarmerRepository;
import com.ricemill.management.procurement.dto.report.FarmerProcurementReportDTO;
import com.ricemill.management.procurement.entity.Procurement;
import com.ricemill.management.procurement.enums.PaymentStatus;
import com.ricemill.management.procurement.repository.ProcurementRepository;
import com.ricemill.management.procurement.service.report.FarmerProcurementReportService;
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
public class FarmerProcurementReportServiceImpl implements FarmerProcurementReportService {

    private static final BigDecimal ZERO = BigDecimal.ZERO;
    private static final int WEIGHT_SCALE = 3;
    private static final int AMOUNT_SCALE = 2;

    private final ProcurementRepository procurementRepository;
    private final FarmerRepository farmerRepository;

    @Override
    public FarmerProcurementReportDTO getFarmerProcurementSummary(Long farmerId) {
        Farmer farmer = farmerRepository.findById(farmerId)
                .orElseThrow(() -> new RuntimeException("Farmer not found with id: " + farmerId));

        BigDecimal totalNetWeight = procurementRepository.sumNetWeightByFarmerId(farmerId);
        BigDecimal totalAmount = procurementRepository.sumTotalAmountByFarmerId(farmerId);
        BigDecimal totalPaidAmount = procurementRepository.sumPaidAmountByFarmerId(farmerId);
        long procurementCount = procurementRepository.countByFarmerIdAndActiveTrue(farmerId);

        String paymentStatus = "UNPAID";
        BigDecimal balance = totalAmount.subtract(totalPaidAmount);
        if (balance.compareTo(ZERO) <= 0) {
            paymentStatus = "PAID";
        } else if (totalPaidAmount.compareTo(ZERO) > 0) {
            paymentStatus = "PARTIALLY_PAID";
        }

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
        List<Procurement> procurements = procurementRepository.findByProcurementDateBetweenAndActiveTrue(startDate, endDate);
        return procurements.stream()
                .map(p -> {
                    Farmer f = p.getFarmer();
                    return new FarmerProcurementReportDTO(
                            f.getId(),
                            f.getFullName(),
                            1,
                            p.getNetWeight().setScale(WEIGHT_SCALE, RoundingMode.HALF_UP),
                            p.getTotalAmount().setScale(AMOUNT_SCALE, RoundingMode.HALF_UP),
                            p.getPaidAmount().setScale(AMOUNT_SCALE, RoundingMode.HALF_UP),
                            p.getBalanceAmount().setScale(AMOUNT_SCALE, RoundingMode.HALF_UP),
                            p.getPaymentStatus().name()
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
}