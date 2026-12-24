package com.ricemill.management.procurement.service;

import com.ricemill.management.common.exception.ResourceNotFoundException;
import com.ricemill.management.config.ModelMapperConfig;
import com.ricemill.management.farmer.entity.Farmer;
import com.ricemill.management.farmer.repository.FarmerRepository;
import com.ricemill.management.procurement.dto.request.ProcurementRequestDTO;
import com.ricemill.management.procurement.dto.response.FarmerProcurementSummaryDTO;
import com.ricemill.management.procurement.dto.response.ProcurementResponseDTO;
import com.ricemill.management.procurement.entity.Procurement;
import com.ricemill.management.procurement.enums.PaymentStatus;
import com.ricemill.management.procurement.mapper.ProcurementMapper;
import com.ricemill.management.procurement.repository.ProcurementRepository;
import com.ricemill.management.procurement.service.impl.ProcurementServiceImpl;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.modelmapper.ModelMapper;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ProcurementServiceImplTest {

    private static final LocalDate PROCUREMENT_DATE = LocalDate.of(2026, 1, 15);

    @Mock
    private ProcurementRepository procurementRepository;

    @Mock
    private FarmerRepository farmerRepository;

    private ProcurementService procurementService;
    private Farmer farmer;

    @BeforeEach
    void setUp() {
        ModelMapper modelMapper = new ModelMapperConfig().modelMapper();
        com.ricemill.management.accounting.repository.AccountRepository accountRepo = org.mockito.Mockito.mock(com.ricemill.management.accounting.repository.AccountRepository.class);
        org.mockito.Mockito.lenient().when(accountRepo.findByAccountCode(org.mockito.ArgumentMatchers.anyString())).thenAnswer(inv -> {
            String code = inv.getArgument(0);
            com.ricemill.management.accounting.entity.Account a = new com.ricemill.management.accounting.entity.Account();
            a.setAccountCode(code);
            a.setAccountName(code);
            a.setAccountType(com.ricemill.management.accounting.enums.AccountType.ASSET);
            a.setCurrentBalance(java.math.BigDecimal.ZERO);
            a.setOpeningBalance(java.math.BigDecimal.ZERO);
            a.setIsActive(true);
            return java.util.Optional.of(a);
        });
        com.ricemill.management.accounting.service.JournalEntryService journalEntryService = org.mockito.Mockito.mock(com.ricemill.management.accounting.service.JournalEntryService.class);
        org.mockito.Mockito.lenient().when(journalEntryService.createEntry(
                org.mockito.ArgumentMatchers.anyString(),
                org.mockito.ArgumentMatchers.anyString(),
                org.mockito.ArgumentMatchers.any(),
                org.mockito.ArgumentMatchers.any()))
                .thenAnswer(inv -> {
                    com.ricemill.management.accounting.entity.JournalEntry entry = new com.ricemill.management.accounting.entity.JournalEntry();
                    entry.setId(1L);
                    entry.setJournalNumber(inv.getArgument(0));
                    entry.setStatus(com.ricemill.management.accounting.entity.JournalEntry.Status.DRAFT);
                    return entry;
                });
        org.mockito.Mockito.lenient().when(journalEntryService.postEntry(org.mockito.ArgumentMatchers.anyLong()))
                .thenAnswer(inv -> {
                    com.ricemill.management.accounting.entity.JournalEntry entry = new com.ricemill.management.accounting.entity.JournalEntry();
                    entry.setId(inv.getArgument(0));
                    entry.setStatus(com.ricemill.management.accounting.entity.JournalEntry.Status.POSTED);
                    return entry;
                });
        procurementService = new ProcurementServiceImpl(
                procurementRepository, farmerRepository, new ProcurementMapper(modelMapper),
                accountRepo,
                org.mockito.Mockito.mock(com.ricemill.management.accounting.repository.JournalEntryRepository.class),
                journalEntryService);

        farmer = new Farmer();
        farmer.setId(1L);
        farmer.setFarmerCode("FRM000001");
        farmer.setFullName("Ravi Kumar");
        farmer.setPhoneNumber("9876543210");
        farmer.setActive(true);
    }

    // --- calculations ---------------------------------------------------------------------

    @Test
    void createProcurementCalculatesDerivedValues() {
        stubActiveFarmer();
        stubCodeGeneration(Optional.empty());

        ProcurementResponseDTO response = procurementService.createProcurement(
                request("1000.000", "200.000", "25.50", "5000.00"));

        assertEquals("PROC-2026-0001", response.getProcurementCode());
        assertAmount("800.000", response.getNetWeight());
        assertAmount("20400.00", response.getTotalAmount());
        assertAmount("5000.00", response.getPaidAmount());
        assertAmount("15400.00", response.getBalanceAmount());
        assertEquals(PaymentStatus.PARTIALLY_PAID, response.getPaymentStatus());

        // Farmer snapshot is exposed in the response.
        assertEquals(1L, response.getFarmerId());
        assertEquals("Ravi Kumar", response.getFarmerName());
        assertEquals("9876543210", response.getFarmerPhoneNumber());
        assertNotNull(response.getProcurementDate());
    }

    @Test
    void createProcurementWithoutPaymentIsUnpaidAndFullyOutstanding() {
        stubActiveFarmer();
        stubCodeGeneration(Optional.empty());

        ProcurementResponseDTO response = procurementService.createProcurement(
                request("1000.000", "0.000", "20.00", null));

        assertAmount("1000.000", response.getNetWeight());
        assertAmount("20000.00", response.getTotalAmount());
        assertAmount("0.00", response.getPaidAmount());
        assertAmount("20000.00", response.getBalanceAmount());
        assertEquals(PaymentStatus.UNPAID, response.getPaymentStatus());
    }

    @Test
    void fullPaymentMarksProcurementAsPaid() {
        stubActiveFarmer();
        stubCodeGeneration(Optional.empty());

        ProcurementResponseDTO response = procurementService.createProcurement(
                request("500.000", "0.000", "20.00", "10000.00"));

        assertAmount("0.00", response.getBalanceAmount());
        assertEquals(PaymentStatus.PAID, response.getPaymentStatus());
    }

    @Test
    void updateRecalculatesDerivedValuesAndKeepsCode() {
        Procurement existing = existingProcurement();
        existing.setProcurementCode("PROC-2026-0004");
        when(procurementRepository.findByIdAndActiveTrue(7L)).thenReturn(Optional.of(existing));
        when(farmerRepository.findById(1L)).thenReturn(Optional.of(farmer));
        when(procurementRepository.saveAndFlush(any(Procurement.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        ProcurementResponseDTO response = procurementService.updateProcurement(
                7L, request("600.000", "100.000", "30.00", "3000.00"));

        assertAmount("500.000", response.getNetWeight());
        assertAmount("15000.00", response.getTotalAmount());
        assertAmount("12000.00", response.getBalanceAmount());
        assertEquals(PaymentStatus.PARTIALLY_PAID, response.getPaymentStatus());
        assertEquals("PROC-2026-0004", response.getProcurementCode());
    }

    @Test
    void procurementCodeContinuesFromHighestExistingSequence() {
        when(farmerRepository.findById(1L)).thenReturn(Optional.of(farmer));

        Procurement previous = new Procurement();
        previous.setProcurementCode("PROC-2026-0009");
        when(procurementRepository.findTopByProcurementCodeStartingWithOrderByProcurementCodeDesc("PROC-2026-"))
                .thenReturn(Optional.of(previous));
        when(procurementRepository.findByProcurementCode("PROC-2026-0010")).thenReturn(Optional.empty());
        when(procurementRepository.save(any(Procurement.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        ProcurementResponseDTO response = procurementService.createProcurement(
                request("100.000", "0.000", "10.00", "0.00"));

        assertEquals("PROC-2026-0010", response.getProcurementCode());
    }

    // --- validation -----------------------------------------------------------------------

    @Test
    void tareWeightGreaterThanGrossWeightIsRejected() {
        stubActiveFarmer();

        ProcurementRequestDTO request = request("500.000", "600.000", "25.00", "0.00");

        IllegalArgumentException ex = assertThrows(IllegalArgumentException.class,
                () -> procurementService.createProcurement(request));
        assertEquals("Tare weight cannot exceed gross weight", ex.getMessage());
        verify(procurementRepository, never()).save(any(Procurement.class));
    }

    @Test
    void nonPositiveGrossWeightIsRejected() {
        stubActiveFarmer();

        IllegalArgumentException ex = assertThrows(IllegalArgumentException.class,
                () -> procurementService.createProcurement(request("0.000", "0.000", "25.00", "0.00")));
        assertEquals("Gross weight must be greater than zero", ex.getMessage());
    }

    @Test
    void paidAmountExceedingTotalAmountIsRejected() {
        stubActiveFarmer();

        ProcurementRequestDTO request = request("1000.000", "0.000", "20.00", "25000.00");

        IllegalArgumentException ex = assertThrows(IllegalArgumentException.class,
                () -> procurementService.createProcurement(request));
        assertTrue(ex.getMessage().startsWith("Paid amount"));
        verify(procurementRepository, never()).save(any(Procurement.class));
    }

    @Test
    void inactiveFarmerCannotBeUsed() {
        farmer.setActive(false);
        when(farmerRepository.findById(1L)).thenReturn(Optional.of(farmer));

        ResourceNotFoundException ex = assertThrows(ResourceNotFoundException.class,
                () -> procurementService.createProcurement(request("100.000", "0.000", "10.00", "0.00")));
        assertTrue(ex.getMessage().contains("inactive"));
    }

    @Test
    void farmerNotFoundIsReported() {
        when(farmerRepository.findById(99L)).thenReturn(Optional.empty());

        ProcurementRequestDTO request = request("100.000", "0.000", "10.00", "0.00");
        request.setFarmerId(99L);

        ResourceNotFoundException ex = assertThrows(ResourceNotFoundException.class,
                () -> procurementService.createProcurement(request));
        assertTrue(ex.getMessage().contains("Farmer not found"));
    }

    @Test
    void missingProcurementIsReported() {
        when(procurementRepository.findByIdAndActiveTrue(42L)).thenReturn(Optional.empty());

        ResourceNotFoundException ex = assertThrows(ResourceNotFoundException.class,
                () -> procurementService.getProcurementById(42L));
        assertTrue(ex.getMessage().contains("Procurement not found"));
    }

    @Test
    void invalidDateRangeIsRejected() {
        IllegalArgumentException ex = assertThrows(IllegalArgumentException.class,
                () -> procurementService.getProcurementsBetweenDates(
                        LocalDate.of(2026, 2, 1), LocalDate.of(2026, 1, 1)));
        assertEquals("startDate must not be after endDate", ex.getMessage());
    }

    // --- reads and soft delete ------------------------------------------------------------

    @Test
    void getAllProcurementsReturnsOnlyActiveRecords() {
        when(procurementRepository.findByActiveTrue()).thenReturn(List.of(existingProcurement()));

        List<ProcurementResponseDTO> result = procurementService.getAllProcurements();

        assertEquals(1, result.size());
        assertEquals("PROC-2026-0001", result.getFirst().getProcurementCode());
    }

    @Test
    void deactivateProcurementSoftDeletesInsteadOfRemoving() {
        Procurement existing = existingProcurement();
        when(procurementRepository.findByIdAndActiveTrue(7L)).thenReturn(Optional.of(existing));
        when(procurementRepository.saveAndFlush(any(Procurement.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        procurementService.deactivateProcurement(7L);

        ArgumentCaptor<Procurement> captor = ArgumentCaptor.forClass(Procurement.class);
        verify(procurementRepository).saveAndFlush(captor.capture());
        assertFalse(captor.getValue().getActive());
        verify(procurementRepository, never()).delete(any(Procurement.class));
        verify(procurementRepository, never()).deleteById(any(Long.class));
    }

    @Test
    void farmerSummaryAggregatesActiveProcurements() {
        when(farmerRepository.findById(1L)).thenReturn(Optional.of(farmer));
        when(procurementRepository.countByFarmerIdAndActiveTrue(1L)).thenReturn(3L);
        when(procurementRepository.sumNetWeightByFarmerId(1L)).thenReturn(new BigDecimal("2400.000"));
        when(procurementRepository.sumTotalAmountByFarmerId(1L)).thenReturn(new BigDecimal("60000.00"));
        when(procurementRepository.sumPaidAmountByFarmerId(1L)).thenReturn(new BigDecimal("25000.00"));

        FarmerProcurementSummaryDTO summary = procurementService.getFarmerProcurementSummary(1L);

        assertEquals(1L, summary.getFarmerId());
        assertEquals("Ravi Kumar", summary.getFarmerName());
        assertEquals(3L, summary.getTotalProcurementCount());
        assertAmount("2400.000", summary.getTotalNetWeight());
        assertAmount("60000.00", summary.getTotalProcurementAmount());
        assertAmount("25000.00", summary.getTotalPaidAmount());
        assertAmount("35000.00", summary.getTotalBalanceAmount());
    }

    @Test
    void farmerSummaryForUnknownFarmerIsReported() {
        when(farmerRepository.findById(5L)).thenReturn(Optional.empty());

        assertThrows(ResourceNotFoundException.class,
                () -> procurementService.getFarmerProcurementSummary(5L));
    }

    @Test
    void getProcurementByIdReturnsActiveProcurement() {
        when(procurementRepository.findByIdAndActiveTrue(7L))
                .thenReturn(Optional.of(existingProcurement()));

        ProcurementResponseDTO response = procurementService.getProcurementById(7L);

        assertEquals(7L, response.getId());
        assertEquals("PROC-2026-0001", response.getProcurementCode());
        assertEquals(PaymentStatus.PARTIALLY_PAID, response.getPaymentStatus());
    }

    @Test
    void getProcurementsByFarmerReturnsActiveProcurements() {
        when(farmerRepository.existsById(1L)).thenReturn(true);
        when(procurementRepository.findByFarmerIdAndActiveTrue(1L))
                .thenReturn(List.of(existingProcurement()));

        List<ProcurementResponseDTO> result = procurementService.getProcurementsByFarmer(1L);

        assertEquals(1, result.size());
        assertEquals("Ravi Kumar", result.getFirst().getFarmerName());
    }

    @Test
    void getProcurementsByUnknownFarmerIsReported() {
        when(farmerRepository.existsById(99L)).thenReturn(false);

        ResourceNotFoundException ex = assertThrows(ResourceNotFoundException.class,
                () -> procurementService.getProcurementsByFarmer(99L));

        assertTrue(ex.getMessage().contains("Farmer not found"));
    }

    @Test
    void searchByFarmerNameReturnsMatches() {
        when(procurementRepository.findByFarmerFullNameContainingIgnoreCaseAndActiveTrue("Ravi"))
                .thenReturn(List.of(existingProcurement()));

        List<ProcurementResponseDTO> result = procurementService.searchByFarmerName(" Ravi ");

        assertEquals(1, result.size());
        assertEquals("PROC-2026-0001", result.getFirst().getProcurementCode());
    }

    @Test
    void blankFarmerNameSearchIsRejected() {
        IllegalArgumentException ex = assertThrows(IllegalArgumentException.class,
                () -> procurementService.searchByFarmerName(" "));

        assertEquals("Search farmer name must not be blank", ex.getMessage());
    }

    @Test
    void dateRangeReturnsProcurementsInsideTheRange() {
        LocalDate start = LocalDate.of(2026, 1, 1);
        LocalDate end = LocalDate.of(2026, 1, 31);
        when(procurementRepository.findByProcurementDateBetweenAndActiveTrue(start, end))
                .thenReturn(List.of(existingProcurement()));

        List<ProcurementResponseDTO> result = procurementService.getProcurementsBetweenDates(start, end);

        assertEquals(1, result.size());
    }

    @Test
    void missingDateRangeBoundaryIsRejected() {
        IllegalArgumentException ex = assertThrows(IllegalArgumentException.class,
                () -> procurementService.getProcurementsBetweenDates(null, LocalDate.of(2026, 1, 31)));

        assertEquals("Both startDate and endDate are required", ex.getMessage());
    }

    // --- helpers --------------------------------------------------------------------------

    private void stubActiveFarmer() {
        when(farmerRepository.findById(1L)).thenReturn(Optional.of(farmer));
    }

    private void stubCodeGeneration(Optional<Procurement> latest) {
        when(procurementRepository
                .findTopByProcurementCodeStartingWithOrderByProcurementCodeDesc("PROC-2026-"))
                .thenReturn(latest);
        when(procurementRepository.findByProcurementCode(anyString())).thenReturn(Optional.empty());
        when(procurementRepository.save(any(Procurement.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));
    }

    private Procurement existingProcurement() {
        Procurement procurement = new Procurement();
        procurement.setId(7L);
        procurement.setProcurementCode("PROC-2026-0001");
        procurement.setFarmer(farmer);
        procurement.setProcurementDate(PROCUREMENT_DATE);
        procurement.setPaddyVariety("BPT 5204");
        procurement.setGrossWeight(new BigDecimal("1000.000"));
        procurement.setTareWeight(new BigDecimal("200.000"));
        procurement.setNetWeight(new BigDecimal("800.000"));
        procurement.setPricePerKg(new BigDecimal("25.50"));
        procurement.setTotalAmount(new BigDecimal("20400.00"));
        procurement.setPaidAmount(new BigDecimal("5000.00"));
        procurement.setBalanceAmount(new BigDecimal("15400.00"));
        procurement.setPaymentStatus(PaymentStatus.PARTIALLY_PAID);
        procurement.setActive(true);
        return procurement;
    }

    private ProcurementRequestDTO request(String grossWeight, String tareWeight,
                                          String pricePerKg, String paidAmount) {
        ProcurementRequestDTO request = new ProcurementRequestDTO();
        request.setFarmerId(1L);
        request.setProcurementDate(PROCUREMENT_DATE);
        request.setPaddyVariety("BPT 5204");
        request.setGrossWeight(new BigDecimal(grossWeight));
        request.setTareWeight(new BigDecimal(tareWeight));
        request.setPricePerKg(new BigDecimal(pricePerKg));
        request.setPaidAmount(paidAmount == null ? null : new BigDecimal(paidAmount));
        request.setVehicleNumber("AP 16 AB 1234");
        request.setNotes("First lot of the season");
        return request;
    }

    private void assertAmount(String expected, BigDecimal actual) {
        assertNotNull(actual, "Expected amount " + expected + " but was null");
        assertEquals(0, new BigDecimal(expected).compareTo(actual),
                () -> "Expected " + expected + " but was " + actual);
    }
}
