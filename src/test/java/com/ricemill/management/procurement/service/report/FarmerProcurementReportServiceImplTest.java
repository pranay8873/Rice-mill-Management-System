package com.ricemill.management.procurement.service.report;

import com.ricemill.management.common.exception.ResourceNotFoundException;
import com.ricemill.management.farmer.entity.Farmer;
import com.ricemill.management.farmer.repository.FarmerRepository;
import com.ricemill.management.procurement.dto.report.FarmerProcurementReportDTO;
import com.ricemill.management.procurement.entity.Procurement;
import com.ricemill.management.procurement.repository.ProcurementRepository;
import com.ricemill.management.procurement.service.report.impl.FarmerProcurementReportServiceImpl;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class FarmerProcurementReportServiceImplTest {

    @Mock
    private ProcurementRepository procurementRepository;

    @Mock
    private FarmerRepository farmerRepository;

    @InjectMocks
    private FarmerProcurementReportServiceImpl reportService;

    private Farmer farmer(Long id, String name) {
        Farmer f = new Farmer();
        f.setId(id);
        f.setFullName(name);
        return f;
    }

    private Procurement procurement(Farmer f, String netWeight, String total, String paid) {
        Procurement p = new Procurement();
        p.setFarmer(f);
        p.setNetWeight(new BigDecimal(netWeight));
        p.setTotalAmount(new BigDecimal(total));
        p.setPaidAmount(new BigDecimal(paid));
        p.setBalanceAmount(new BigDecimal(total).subtract(new BigDecimal(paid)));
        p.setActive(true);
        return p;
    }

    @Test
    void getFarmerProcurementSummary_zeroLotsReturnsNoTransactionsInsteadOfPaid() {
        Farmer f = farmer(1L, "Ravi");
        when(farmerRepository.findById(1L)).thenReturn(Optional.of(f));
        when(procurementRepository.sumNetWeightByFarmerId(1L)).thenReturn(BigDecimal.ZERO);
        when(procurementRepository.sumTotalAmountByFarmerId(1L)).thenReturn(BigDecimal.ZERO);
        when(procurementRepository.sumPaidAmountByFarmerId(1L)).thenReturn(BigDecimal.ZERO);
        when(procurementRepository.countByFarmerIdAndActiveTrue(1L)).thenReturn(0L);

        FarmerProcurementReportDTO dto = reportService.getFarmerProcurementSummary(1L);

        assertEquals(0L, dto.getProcurementCount());
        assertEquals("NO_TRANSACTIONS", dto.getPaymentStatus());
    }

    @Test
    void getFarmerProcurementSummary_missingFarmerThrowsResourceNotFound() {
        when(farmerRepository.findById(99L)).thenReturn(Optional.empty());
        assertThrows(ResourceNotFoundException.class, () -> reportService.getFarmerProcurementSummary(99L));
    }

    @Test
    void getProcurementsByDateRange_aggregatesMultipleLotsPerFarmer() {
        LocalDate start = LocalDate.of(2026, 1, 1);
        LocalDate end = LocalDate.of(2026, 1, 31);
        Farmer f1 = farmer(1L, "Ravi");
        Farmer f2 = farmer(2L, "Sita");

        when(procurementRepository.findByProcurementDateBetweenAndActiveTrue(start, end))
                .thenReturn(List.of(
                        procurement(f1, "100.500", "2000.00", "2000.00"),
                        procurement(f2, "50.000", "1000.00", "0.00"),
                        procurement(f1, "49.500", "1000.00", "500.00")
                ));

        List<FarmerProcurementReportDTO> rows = reportService.getProcurementsByDateRange(start, end);

        assertEquals(2, rows.size());

        FarmerProcurementReportDTO ravi = rows.get(0);
        assertEquals(1L, ravi.getFarmerId());
        assertEquals(2L, ravi.getProcurementCount());
        assertEquals(0, ravi.getTotalNetWeight().compareTo(new BigDecimal("150.000")));
        assertEquals(0, ravi.getTotalAmount().compareTo(new BigDecimal("3000.00")));
        assertEquals(0, ravi.getTotalPaidAmount().compareTo(new BigDecimal("2500.00")));
        assertEquals(0, ravi.getTotalBalanceAmount().compareTo(new BigDecimal("500.00")));
        assertEquals("PARTIALLY_PAID", ravi.getPaymentStatus());

        FarmerProcurementReportDTO sita = rows.get(1);
        assertEquals(2L, sita.getFarmerId());
        assertEquals(1L, sita.getProcurementCount());
        assertEquals("UNPAID", sita.getPaymentStatus());
    }

    @Test
    void getProcurementsByDateRange_rejectsReversedDates() {
        assertThrows(IllegalArgumentException.class, () ->
                reportService.getProcurementsByDateRange(
                        LocalDate.of(2026, 2, 1),
                        LocalDate.of(2026, 1, 1)));
    }
}
