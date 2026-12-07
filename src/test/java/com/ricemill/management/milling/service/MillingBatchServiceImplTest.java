package com.ricemill.management.milling.service;

import com.ricemill.management.common.exception.ResourceNotFoundException;
import com.ricemill.management.config.ModelMapperConfig;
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
import com.ricemill.management.milling.service.impl.MillingBatchServiceImpl;
import com.ricemill.management.procurement.entity.Procurement;
import com.ricemill.management.procurement.enums.PaymentStatus;
import com.ricemill.management.procurement.repository.ProcurementRepository;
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
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class MillingBatchServiceImplTest {

    private static final LocalDate MILLING_DATE = LocalDate.of(2026, 2, 10);

    @Mock
    private MillingBatchRepository millingBatchRepository;

    @Mock
    private ProcurementRepository procurementRepository;

    @Mock
    private FarmerRepository farmerRepository;

    private MillingBatchService millingBatchService;
    private Farmer farmer;
    private Procurement procurement;

    @BeforeEach
    void setUp() {
        ModelMapper modelMapper = new ModelMapperConfig().modelMapper();
        millingBatchService = new MillingBatchServiceImpl(
                millingBatchRepository, procurementRepository, farmerRepository,
                new MillingBatchMapper(modelMapper));

        farmer = new Farmer();
        farmer.setId(1L);
        farmer.setFarmerCode("FRM000001");
        farmer.setFullName("Ravi Kumar");
        farmer.setPhoneNumber("9876543210");
        farmer.setActive(true);

        procurement = new Procurement();
        procurement.setId(10L);
        procurement.setProcurementCode("PROC-2026-0001");
        procurement.setFarmer(farmer);
        procurement.setProcurementDate(LocalDate.of(2026, 1, 15));
        procurement.setPaddyVariety("BPT 5204");
        procurement.setGrossWeight(new BigDecimal("1000.000"));
        procurement.setTareWeight(new BigDecimal("0.000"));
        procurement.setNetWeight(new BigDecimal("1000.000"));
        procurement.setPricePerKg(new BigDecimal("20.00"));
        procurement.setTotalAmount(new BigDecimal("20000.00"));
        procurement.setPaidAmount(new BigDecimal("0.00"));
        procurement.setBalanceAmount(new BigDecimal("20000.00"));
        procurement.setPaymentStatus(PaymentStatus.UNPAID);
        procurement.setActive(true);
    }

    // --- creation and calculations ---------------------------------------------------------

    @Test
    void createDirectProcurementBatchCalculatesOutputLossChargeAndOwnership() {
        stubActiveFarmer();
        stubProcurementWithRemaining(BigDecimal.ZERO);
        stubCodeGeneration(Optional.empty());

        MillingBatchResponseDTO response = millingBatchService.createMillingBatch(
                directRequest("1000.000", "600.000", "150.000", "100.000", "100.000", "2.00", "500.00"));

        assertEquals("MILL-2026-0001", response.getBatchCode());
        assertEquals(MillingType.DIRECT_PROCUREMENT, response.getMillingType());
        assertEquals(OwnershipType.MILL_OWNED, response.getOwnershipType());
        assertAmount("1000.000", response.getInputPaddyWeight());
        assertAmount("950.000", response.getTotalOutputWeight());
        assertAmount("50.000", response.getProcessingLossWeight());
        assertAmount("2000.00", response.getTotalMillingCharge());
        assertAmount("500.00", response.getPaidAmount());
        assertAmount("1500.00", response.getBalanceAmount());
        assertEquals(PaymentStatus.PARTIALLY_PAID, response.getPaymentStatus());

        // Snapshot fields from the farmer and the linked procurement.
        assertEquals(1L, response.getFarmerId());
        assertEquals("Ravi Kumar", response.getFarmerName());
        assertEquals("9876543210", response.getFarmerPhoneNumber());
        assertEquals(10L, response.getProcurementId());
        assertEquals("PROC-2026-0001", response.getProcurementCode());
    }

    @Test
    void createCustomMillingBatchIsFarmerOwnedAndUnlinkedFromProcurement() {
        stubActiveFarmer();
        stubCodeGeneration(Optional.empty());

        MillingBatchResponseDTO response = millingBatchService.createMillingBatch(
                customRequest("500.000", "300.000", "80.000", "50.000", "40.000", "1.50", "750.00"));

        assertEquals(MillingType.CUSTOM_MILLING, response.getMillingType());
        assertEquals(OwnershipType.FARMER_OWNED, response.getOwnershipType());
        assertNull(response.getProcurementId());
        assertNull(response.getProcurementCode());
        assertAmount("470.000", response.getTotalOutputWeight());
        assertAmount("30.000", response.getProcessingLossWeight());
        assertAmount("750.00", response.getTotalMillingCharge());
        assertAmount("0.00", response.getBalanceAmount());
        assertEquals(PaymentStatus.PAID, response.getPaymentStatus());
    }

    @Test
    void customMillingWithoutPaymentIsUnpaid() {
        stubActiveFarmer();
        stubCodeGeneration(Optional.empty());

        MillingBatchResponseDTO response = millingBatchService.createMillingBatch(
                customRequest("200.000", "100.000", "50.000", "20.000", "20.000", "2.00", null));

        assertAmount("400.00", response.getTotalMillingCharge());
        assertAmount("0.00", response.getPaidAmount());
        assertAmount("400.00", response.getBalanceAmount());
        assertEquals(PaymentStatus.UNPAID, response.getPaymentStatus());
    }

    @Test
    void customMillingPartiallyPaidIsMarkedPartiallyPaid() {
        stubActiveFarmer();
        stubCodeGeneration(Optional.empty());

        MillingBatchResponseDTO response = millingBatchService.createMillingBatch(
                customRequest("200.000", "100.000", "50.000", "20.000", "20.000", "2.00", "150.00"));

        assertAmount("250.00", response.getBalanceAmount());
        assertEquals(PaymentStatus.PARTIALLY_PAID, response.getPaymentStatus());
    }

    @Test
    void zeroChargeDirectProcurementBatchIsPaidEvenWithoutPayment() {
        stubActiveFarmer();
        stubProcurementWithRemaining(BigDecimal.ZERO);
        stubCodeGeneration(Optional.empty());

        MillingBatchResponseDTO response = millingBatchService.createMillingBatch(
                directRequest("500.000", "300.000", "100.000", "50.000", "40.000", "0.00", null));

        assertAmount("0.00", response.getTotalMillingCharge());
        assertAmount("0.00", response.getBalanceAmount());
        assertEquals(PaymentStatus.PAID, response.getPaymentStatus());
        assertEquals(OwnershipType.MILL_OWNED, response.getOwnershipType());
    }

    @Test
    void batchCodeContinuesFromHighestExistingSequence() {
        when(farmerRepository.findById(1L)).thenReturn(Optional.of(farmer));

        MillingBatch previous = new MillingBatch();
        previous.setBatchCode("MILL-2026-0009");
        when(millingBatchRepository.findTopByBatchCodeStartingWithOrderByBatchCodeDesc("MILL-2026-"))
                .thenReturn(Optional.of(previous));
        when(millingBatchRepository.findByBatchCode("MILL-2026-0010")).thenReturn(Optional.empty());
        when(millingBatchRepository.save(any(MillingBatch.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        MillingBatchResponseDTO response = millingBatchService.createMillingBatch(
                customRequest("100.000", "60.000", "20.000", "10.000", "5.000", "1.00", "0.00"));

        assertEquals("MILL-2026-0010", response.getBatchCode());
    }

    // --- validation ------------------------------------------------------------------------

    @Test
    void inputPaddyWeightMustBePositive() {
        stubActiveFarmer();

        IllegalArgumentException ex = assertThrows(IllegalArgumentException.class,
                () -> millingBatchService.createMillingBatch(
                        customRequest("0.000", "0.000", "0.000", "0.000", "0.000", "1.00", "0.00")));

        assertEquals("Input paddy weight must be greater than zero", ex.getMessage());
        verify(millingBatchRepository, never()).save(any(MillingBatch.class));
    }

    @Test
    void totalOutputWeightCannotExceedInput() {
        stubActiveFarmer();

        IllegalArgumentException ex = assertThrows(IllegalArgumentException.class,
                () -> millingBatchService.createMillingBatch(
                        customRequest("100.000", "80.000", "20.000", "10.000", "5.000", "1.00", "0.00")));

        assertTrue(ex.getMessage().contains("cannot exceed input paddy weight"));
        verify(millingBatchRepository, never()).save(any(MillingBatch.class));
    }

    @Test
    void processingLossCannotBeNegative() {
        stubActiveFarmer();

        IllegalArgumentException ex = assertThrows(IllegalArgumentException.class,
                () -> millingBatchService.createMillingBatch(
                        customRequest("100.000", "100.000", "1.000", "0.000", "0.000", "1.00", "0.00")));

        assertTrue(ex.getMessage().contains("cannot exceed input paddy weight"));
    }

    @Test
    void negativeOutputWeightIsRejected() {
        stubActiveFarmer();

        MillingBatchRequestDTO request =
                customRequest("100.000", "60.000", "20.000", "10.000", "5.000", "1.00", "0.00");
        request.setBranWeight(new BigDecimal("-1.000"));

        IllegalArgumentException ex = assertThrows(IllegalArgumentException.class,
                () -> millingBatchService.createMillingBatch(request));

        assertEquals("Bran weight must be greater than or equal to zero", ex.getMessage());
    }

    @Test
    void paidAmountCannotExceedMillingCharge() {
        stubActiveFarmer();

        IllegalArgumentException ex = assertThrows(IllegalArgumentException.class,
                () -> millingBatchService.createMillingBatch(
                        customRequest("100.000", "60.000", "20.000", "10.000", "5.000", "1.00", "150.00")));

        assertTrue(ex.getMessage().startsWith("Paid amount"));
        verify(millingBatchRepository, never()).save(any(MillingBatch.class));
    }

    @Test
    void negativeMillingChargeIsRejected() {
        stubActiveFarmer();

        IllegalArgumentException ex = assertThrows(IllegalArgumentException.class,
                () -> millingBatchService.createMillingBatch(
                        customRequest("100.000", "60.000", "20.000", "10.000", "5.000", "-1.00", "0.00")));

        assertEquals("Milling charge per kg must be greater than or equal to zero", ex.getMessage());
    }

    @Test
    void directProcurementMillingRequiresProcurementId() {
        stubActiveFarmer();

        MillingBatchRequestDTO request =
                directRequest("100.000", "60.000", "20.000", "10.000", "5.000", "1.00", "0.00");
        request.setProcurementId(null);

        IllegalArgumentException ex = assertThrows(IllegalArgumentException.class,
                () -> millingBatchService.createMillingBatch(request));

        assertEquals("Procurement id is required for direct procurement milling", ex.getMessage());
    }

    @Test
    void customMillingMustNotReferenceAProcurement() {
        stubActiveFarmer();

        MillingBatchRequestDTO request =
                customRequest("100.000", "60.000", "20.000", "10.000", "5.000", "1.00", "0.00");
        request.setProcurementId(10L);

        IllegalArgumentException ex = assertThrows(IllegalArgumentException.class,
                () -> millingBatchService.createMillingBatch(request));

        assertEquals("Procurement id must not be provided for custom milling", ex.getMessage());
    }

    @Test
    void inactiveFarmerCannotBeUsed() {
        farmer.setActive(false);
        when(farmerRepository.findById(1L)).thenReturn(Optional.of(farmer));

        ResourceNotFoundException ex = assertThrows(ResourceNotFoundException.class,
                () -> millingBatchService.createMillingBatch(
                        customRequest("100.000", "60.000", "20.000", "10.000", "5.000", "1.00", "0.00")));

        assertTrue(ex.getMessage().contains("inactive"));
    }

    @Test
    void missingFarmerIsReported() {
        when(farmerRepository.findById(1L)).thenReturn(Optional.empty());

        ResourceNotFoundException ex = assertThrows(ResourceNotFoundException.class,
                () -> millingBatchService.createMillingBatch(
                        customRequest("100.000", "60.000", "20.000", "10.000", "5.000", "1.00", "0.00")));

        assertTrue(ex.getMessage().contains("Farmer not found"));
    }

    @Test
    void missingProcurementIsReported() {
        stubActiveFarmer();
        when(procurementRepository.findByIdAndActiveTrueForUpdate(10L)).thenReturn(Optional.empty());

        ResourceNotFoundException ex = assertThrows(ResourceNotFoundException.class,
                () -> millingBatchService.createMillingBatch(
                        directRequest("100.000", "60.000", "20.000", "10.000", "5.000", "1.00", "0.00")));

        assertTrue(ex.getMessage().contains("Procurement not found"));
    }

    @Test
    void inactiveProcurementCannotBeProcessed() {
        stubActiveFarmer();
        // The locking finder only returns active procurements, so an inactive row is invisible.
        when(procurementRepository.findByIdAndActiveTrueForUpdate(10L)).thenReturn(Optional.empty());

        ResourceNotFoundException ex = assertThrows(ResourceNotFoundException.class,
                () -> millingBatchService.createMillingBatch(
                        directRequest("100.000", "60.000", "20.000", "10.000", "5.000", "1.00", "0.00")));

        assertTrue(ex.getMessage().contains("Procurement not found"));
    }

    @Test
    void procurementBelongingToAnotherFarmerIsRejected() {
        stubActiveFarmer();

        Farmer otherFarmer = new Farmer();
        otherFarmer.setId(2L);
        otherFarmer.setFullName("Suresh Rao");
        procurement.setFarmer(otherFarmer);
        when(procurementRepository.findByIdAndActiveTrueForUpdate(10L)).thenReturn(Optional.of(procurement));

        IllegalArgumentException ex = assertThrows(IllegalArgumentException.class,
                () -> millingBatchService.createMillingBatch(
                        directRequest("100.000", "60.000", "20.000", "10.000", "5.000", "1.00", "0.00")));

        assertTrue(ex.getMessage().contains("does not belong to farmer"));
    }

    @Test
    void inputWeightCannotExceedRemainingProcurementWeight() {
        stubActiveFarmer();
        stubProcurementWithRemaining(new BigDecimal("600.000"));

        IllegalArgumentException ex = assertThrows(IllegalArgumentException.class,
                () -> millingBatchService.createMillingBatch(
                        directRequest("500.000", "300.000", "100.000", "50.000", "40.000", "0.00", "0.00")));

        assertTrue(ex.getMessage().contains("exceeds remaining procurement weight"));
        verify(millingBatchRepository, never()).save(any(MillingBatch.class));
    }

    @Test
    void fullyProcessedProcurementCannotBeMilledAgain() {
        stubActiveFarmer();
        stubProcurementWithRemaining(new BigDecimal("1000.000"));

        IllegalArgumentException ex = assertThrows(IllegalArgumentException.class,
                () -> millingBatchService.createMillingBatch(
                        directRequest("1.000", "0.600", "0.200", "0.100", "0.050", "0.00", "0.00")));

        assertTrue(ex.getMessage().contains("exceeds remaining procurement weight"));
    }

    // --- reads, updates and soft delete ----------------------------------------------------

    @Test
    void getMillingBatchByIdReturnsBatch() {
        when(millingBatchRepository.findByIdAndActiveTrue(7L)).thenReturn(Optional.of(existingBatch()));

        MillingBatchResponseDTO response = millingBatchService.getMillingBatchById(7L);

        assertEquals(7L, response.getId());
        assertEquals("MILL-2026-0001", response.getBatchCode());
        assertEquals(OwnershipType.MILL_OWNED, response.getOwnershipType());
    }

    @Test
    void missingMillingBatchIsReported() {
        when(millingBatchRepository.findByIdAndActiveTrue(42L)).thenReturn(Optional.empty());

        ResourceNotFoundException ex = assertThrows(ResourceNotFoundException.class,
                () -> millingBatchService.getMillingBatchById(42L));

        assertTrue(ex.getMessage().contains("MillingBatch not found"));
    }

    @Test
    void getAllMillingBatchesReturnsActiveRecords() {
        when(millingBatchRepository.findByActiveTrue()).thenReturn(List.of(existingBatch()));

        List<MillingBatchResponseDTO> result = millingBatchService.getAllMillingBatches();

        assertEquals(1, result.size());
        assertEquals("MILL-2026-0001", result.getFirst().getBatchCode());
    }

    @Test
    void updateRecalculatesDerivedValuesAndKeepsCode() {
        MillingBatch existing = existingBatch();
        when(millingBatchRepository.findByIdAndActiveTrue(7L)).thenReturn(Optional.of(existing));
        when(farmerRepository.findById(1L)).thenReturn(Optional.of(farmer));
        when(procurementRepository.findByIdAndActiveTrueForUpdate(10L)).thenReturn(Optional.of(procurement));
        // The batch's own 1000 kg is already counted, so only 1000 kg remains available.
        when(millingBatchRepository.sumInputPaddyWeightByProcurementId(10L))
                .thenReturn(new BigDecimal("1000.000"));
        when(millingBatchRepository.saveAndFlush(any(MillingBatch.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        MillingBatchResponseDTO response = millingBatchService.updateMillingBatch(7L,
                directRequest("1000.000", "500.000", "200.000", "100.000", "100.000", "3.00", "1000.00"));

        assertEquals("MILL-2026-0001", response.getBatchCode());
        assertAmount("900.000", response.getTotalOutputWeight());
        assertAmount("100.000", response.getProcessingLossWeight());
        assertAmount("3000.00", response.getTotalMillingCharge());
        assertAmount("2000.00", response.getBalanceAmount());
        assertEquals(PaymentStatus.PARTIALLY_PAID, response.getPaymentStatus());
        assertEquals(OwnershipType.MILL_OWNED, response.getOwnershipType());
    }

    @Test
    void updateCannotExceedRemainingProcurementWeight() {
        MillingBatch existing = existingBatch();
        when(millingBatchRepository.findByIdAndActiveTrue(7L)).thenReturn(Optional.of(existing));
        when(farmerRepository.findById(1L)).thenReturn(Optional.of(farmer));
        when(procurementRepository.findByIdAndActiveTrueForUpdate(10L)).thenReturn(Optional.of(procurement));
        when(millingBatchRepository.sumInputPaddyWeightByProcurementId(10L))
                .thenReturn(new BigDecimal("1000.000"));

        MillingBatchRequestDTO request =
                directRequest("1500.000", "900.000", "300.000", "100.000", "100.000", "1.00", "0.00");

        assertThrows(IllegalArgumentException.class,
                () -> millingBatchService.updateMillingBatch(7L, request));
    }

    @Test
    void updateMissingBatchIsReported() {
        when(millingBatchRepository.findByIdAndActiveTrue(99L)).thenReturn(Optional.empty());

        assertThrows(ResourceNotFoundException.class,
                () -> millingBatchService.updateMillingBatch(99L,
                        customRequest("100.000", "60.000", "20.000", "10.000", "5.000", "1.00", "0.00")));
    }

    @Test
    void deactivateMillingBatchSoftDeletes() {
        MillingBatch existing = existingBatch();
        when(millingBatchRepository.findByIdAndActiveTrue(7L)).thenReturn(Optional.of(existing));
        when(millingBatchRepository.saveAndFlush(any(MillingBatch.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        millingBatchService.deactivateMillingBatch(7L);

        assertFalse(existing.getActive());

        ArgumentCaptor<MillingBatch> captor = ArgumentCaptor.forClass(MillingBatch.class);
        verify(millingBatchRepository).saveAndFlush(captor.capture());
        assertFalse(captor.getValue().getActive());
        verify(millingBatchRepository, never()).delete(any(MillingBatch.class));
        verify(millingBatchRepository, never()).deleteById(any(Long.class));
    }

    @Test
    void getMillingBatchesByFarmerReturnsBatches() {
        when(farmerRepository.existsById(1L)).thenReturn(true);
        when(millingBatchRepository.findByFarmerIdAndActiveTrue(1L))
                .thenReturn(List.of(existingBatch()));

        List<MillingBatchResponseDTO> result = millingBatchService.getMillingBatchesByFarmer(1L);

        assertEquals(1, result.size());
        assertEquals(1L, result.getFirst().getFarmerId());
    }

    @Test
    void getMillingBatchesByUnknownFarmerIsReported() {
        when(farmerRepository.existsById(99L)).thenReturn(false);

        ResourceNotFoundException ex = assertThrows(ResourceNotFoundException.class,
                () -> millingBatchService.getMillingBatchesByFarmer(99L));

        assertTrue(ex.getMessage().contains("Farmer not found"));
    }

    @Test
    void getMillingBatchesByProcurementReturnsBatches() {
        when(procurementRepository.existsById(10L)).thenReturn(true);
        when(millingBatchRepository.findByProcurementIdAndActiveTrue(10L))
                .thenReturn(List.of(existingBatch()));

        List<MillingBatchResponseDTO> result = millingBatchService.getMillingBatchesByProcurement(10L);

        assertEquals(1, result.size());
        assertEquals("PROC-2026-0001", result.getFirst().getProcurementCode());
    }

    @Test
    void getMillingBatchesByUnknownProcurementIsReported() {
        when(procurementRepository.existsById(99L)).thenReturn(false);

        ResourceNotFoundException ex = assertThrows(ResourceNotFoundException.class,
                () -> millingBatchService.getMillingBatchesByProcurement(99L));

        assertTrue(ex.getMessage().contains("Procurement not found"));
    }

    @Test
    void dateRangeReturnsBatches() {
        LocalDate start = LocalDate.of(2026, 2, 1);
        LocalDate end = LocalDate.of(2026, 2, 28);
        when(millingBatchRepository.findByMillingDateBetweenAndActiveTrue(start, end))
                .thenReturn(List.of(existingBatch()));

        assertEquals(1, millingBatchService.getMillingBatchesBetweenDates(start, end).size());
    }

    @Test
    void invalidDateRangeIsRejected() {
        IllegalArgumentException ex = assertThrows(IllegalArgumentException.class,
                () -> millingBatchService.getMillingBatchesBetweenDates(
                        LocalDate.of(2026, 3, 1), LocalDate.of(2026, 2, 1)));

        assertEquals("startDate must not be after endDate", ex.getMessage());
    }

    @Test
    void searchByFarmerNameReturnsBatches() {
        when(millingBatchRepository.findByFarmerFullNameContainingIgnoreCaseAndActiveTrue("Ravi"))
                .thenReturn(List.of(existingBatch()));

        assertEquals(1, millingBatchService.searchByFarmerName(" Ravi ").size());
    }

    @Test
    void blankFarmerNameSearchIsRejected() {
        IllegalArgumentException ex = assertThrows(IllegalArgumentException.class,
                () -> millingBatchService.searchByFarmerName(" "));

        assertEquals("Search farmer name must not be blank", ex.getMessage());
    }

    @Test
    void farmerMillingSummaryAggregatesActiveBatches() {
        when(farmerRepository.findById(1L)).thenReturn(Optional.of(farmer));
        when(millingBatchRepository.countByFarmerIdAndActiveTrue(1L)).thenReturn(2L);
        when(millingBatchRepository.sumInputPaddyWeightByFarmerId(1L))
                .thenReturn(new BigDecimal("2000.000"));
        when(millingBatchRepository.sumTotalOutputWeightByFarmerId(1L))
                .thenReturn(new BigDecimal("1800.000"));
        when(millingBatchRepository.sumTotalMillingChargeByFarmerId(1L))
                .thenReturn(new BigDecimal("4000.00"));
        when(millingBatchRepository.sumPaidAmountByFarmerId(1L))
                .thenReturn(new BigDecimal("1500.00"));

        FarmerMillingSummaryDTO summary = millingBatchService.getFarmerMillingSummary(1L);

        assertEquals(1L, summary.getFarmerId());
        assertEquals("Ravi Kumar", summary.getFarmerName());
        assertEquals(2L, summary.getTotalBatchCount());
        assertAmount("2000.000", summary.getTotalInputPaddyWeight());
        assertAmount("1800.000", summary.getTotalOutputWeight());
        assertAmount("4000.00", summary.getTotalMillingCharge());
        assertAmount("1500.00", summary.getTotalPaidAmount());
        assertAmount("2500.00", summary.getTotalBalanceAmount());
    }

    @Test
    void farmerMillingSummaryForUnknownFarmerIsReported() {
        when(farmerRepository.findById(5L)).thenReturn(Optional.empty());

        assertThrows(ResourceNotFoundException.class,
                () -> millingBatchService.getFarmerMillingSummary(5L));
    }

    // --- helpers ---------------------------------------------------------------------------

    private void stubActiveFarmer() {
        when(farmerRepository.findById(1L)).thenReturn(Optional.of(farmer));
    }

    private void stubProcurementWithRemaining(BigDecimal alreadyProcessed) {
        when(procurementRepository.findByIdAndActiveTrueForUpdate(10L)).thenReturn(Optional.of(procurement));
        when(millingBatchRepository.sumInputPaddyWeightByProcurementId(10L)).thenReturn(alreadyProcessed);
    }

    private void stubCodeGeneration(Optional<MillingBatch> latest) {
        when(millingBatchRepository.findTopByBatchCodeStartingWithOrderByBatchCodeDesc("MILL-2026-"))
                .thenReturn(latest);
        when(millingBatchRepository.findByBatchCode(anyString())).thenReturn(Optional.empty());
        when(millingBatchRepository.save(any(MillingBatch.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));
    }

    private MillingBatchRequestDTO directRequest(String input, String headRice, String brokenRice,
                                                 String bran, String husk, String chargePerKg,
                                                 String paidAmount) {
        MillingBatchRequestDTO request = baseRequest(input, headRice, brokenRice, bran, husk,
                chargePerKg, paidAmount);
        request.setMillingType(MillingType.DIRECT_PROCUREMENT);
        request.setProcurementId(10L);
        return request;
    }

    private MillingBatchRequestDTO customRequest(String input, String headRice, String brokenRice,
                                                 String bran, String husk, String chargePerKg,
                                                 String paidAmount) {
        MillingBatchRequestDTO request = baseRequest(input, headRice, brokenRice, bran, husk,
                chargePerKg, paidAmount);
        request.setMillingType(MillingType.CUSTOM_MILLING);
        request.setProcurementId(null);
        return request;
    }

    private MillingBatchRequestDTO baseRequest(String input, String headRice, String brokenRice,
                                               String bran, String husk, String chargePerKg,
                                               String paidAmount) {
        MillingBatchRequestDTO request = new MillingBatchRequestDTO();
        request.setFarmerId(1L);
        request.setMillingDate(MILLING_DATE);
        request.setPaddyVariety("BPT 5204");
        request.setInputPaddyWeight(new BigDecimal(input));
        request.setHeadRiceWeight(new BigDecimal(headRice));
        request.setBrokenRiceWeight(new BigDecimal(brokenRice));
        request.setBranWeight(new BigDecimal(bran));
        request.setHuskWeight(new BigDecimal(husk));
        request.setMillingChargePerKg(chargePerKg == null ? null : new BigDecimal(chargePerKg));
        request.setPaidAmount(paidAmount == null ? null : new BigDecimal(paidAmount));
        request.setNotes("Morning shift");
        return request;
    }

    private MillingBatch existingBatch() {
        MillingBatch batch = new MillingBatch();
        batch.setId(7L);
        batch.setBatchCode("MILL-2026-0001");
        batch.setMillingType(MillingType.DIRECT_PROCUREMENT);
        batch.setFarmer(farmer);
        batch.setProcurement(procurement);
        batch.setMillingDate(MILLING_DATE);
        batch.setPaddyVariety("BPT 5204");
        batch.setInputPaddyWeight(new BigDecimal("1000.000"));
        batch.setHeadRiceWeight(new BigDecimal("600.000"));
        batch.setBrokenRiceWeight(new BigDecimal("150.000"));
        batch.setBranWeight(new BigDecimal("100.000"));
        batch.setHuskWeight(new BigDecimal("100.000"));
        batch.setTotalOutputWeight(new BigDecimal("950.000"));
        batch.setProcessingLossWeight(new BigDecimal("50.000"));
        batch.setMillingChargePerKg(new BigDecimal("2.00"));
        batch.setTotalMillingCharge(new BigDecimal("2000.00"));
        batch.setPaidAmount(new BigDecimal("500.00"));
        batch.setBalanceAmount(new BigDecimal("1500.00"));
        batch.setPaymentStatus(PaymentStatus.PARTIALLY_PAID);
        batch.setOwnershipType(OwnershipType.MILL_OWNED);
        batch.setActive(true);
        return batch;
    }

    private void assertAmount(String expected, BigDecimal actual) {
        assertNotNull(actual, "Expected amount " + expected + " but was null");
        assertEquals(0, new BigDecimal(expected).compareTo(actual),
                () -> "Expected " + expected + " but was " + actual);
    }
}
