package com.ricemill.management.milling.mapper;

import com.ricemill.management.config.ModelMapperConfig;
import com.ricemill.management.farmer.entity.Farmer;
import com.ricemill.management.milling.dto.request.MillingBatchRequestDTO;
import com.ricemill.management.milling.dto.response.MillingBatchResponseDTO;
import com.ricemill.management.milling.entity.MillingBatch;
import com.ricemill.management.milling.enums.MillingType;
import com.ricemill.management.milling.enums.OwnershipType;
import com.ricemill.management.procurement.entity.Procurement;
import com.ricemill.management.procurement.enums.PaymentStatus;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.modelmapper.ModelMapper;

import java.math.BigDecimal;
import java.time.LocalDate;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Verifies field mapping in both directions, including the farmer/procurement snapshot and the
 * derived columns that must be exposed but never accepted from a client.
 */
class MillingBatchMapperTest {

    private MillingBatchMapper millingBatchMapper;

    @BeforeEach
    void setUp() {
        ModelMapper modelMapper = new ModelMapperConfig().modelMapper();
        millingBatchMapper = new MillingBatchMapper(modelMapper);
    }

    @Test
    void requestToEntityMapsEditableFieldsOnly() {
        MillingBatch batch = millingBatchMapper.toEntity(request());

        assertEquals(MillingType.DIRECT_PROCUREMENT, batch.getMillingType());
        assertEquals(LocalDate.of(2026, 2, 10), batch.getMillingDate());
        assertEquals("BPT 5204", batch.getPaddyVariety());
        assertAmount("1000.000", batch.getInputPaddyWeight());
        assertAmount("600.000", batch.getHeadRiceWeight());
        assertAmount("150.000", batch.getBrokenRiceWeight());
        assertAmount("100.000", batch.getBranWeight());
        assertAmount("100.000", batch.getHuskWeight());
        assertAmount("2.00", batch.getMillingChargePerKg());
        assertAmount("500.00", batch.getPaidAmount());
        assertEquals("Morning shift", batch.getNotes());

        assertNull(batch.getId());
        assertNull(batch.getBatchCode());
        assertNull(batch.getFarmer());
        assertNull(batch.getProcurement());
        assertNull(batch.getTotalOutputWeight());
        assertNull(batch.getProcessingLossWeight());
        assertNull(batch.getTotalMillingCharge());
        assertNull(batch.getBalanceAmount());
        assertNull(batch.getPaymentStatus());
        assertNull(batch.getOwnershipType());
        assertTrue(batch.getActive());
    }

    @Test
    void entityToResponseMapsFarmerProcurementAndCalculatedFields() {
        MillingBatch batch = existingBatch();

        MillingBatchResponseDTO response = millingBatchMapper.toResponse(batch);

        assertEquals(7L, response.getId());
        assertEquals("MILL-2026-0001", response.getBatchCode());
        assertEquals(MillingType.DIRECT_PROCUREMENT, response.getMillingType());
        assertEquals(1L, response.getFarmerId());
        assertEquals("Ravi Kumar", response.getFarmerName());
        assertEquals("9876543210", response.getFarmerPhoneNumber());
        assertEquals(10L, response.getProcurementId());
        assertEquals("PROC-2026-0001", response.getProcurementCode());
        assertAmount("1000.000", response.getInputPaddyWeight());
        assertAmount("950.000", response.getTotalOutputWeight());
        assertAmount("50.000", response.getProcessingLossWeight());
        assertAmount("2000.00", response.getTotalMillingCharge());
        assertAmount("1500.00", response.getBalanceAmount());
        assertEquals(PaymentStatus.PARTIALLY_PAID, response.getPaymentStatus());
        assertEquals(OwnershipType.MILL_OWNED, response.getOwnershipType());
    }

    @Test
    void entityToResponseWithoutProcurementLeavesProcurementFieldsEmpty() {
        MillingBatch batch = existingBatch();
        batch.setProcurement(null);
        batch.setMillingType(MillingType.CUSTOM_MILLING);
        batch.setOwnershipType(OwnershipType.FARMER_OWNED);

        MillingBatchResponseDTO response = millingBatchMapper.toResponse(batch);

        assertNull(response.getProcurementId());
        assertNull(response.getProcurementCode());
        assertEquals(OwnershipType.FARMER_OWNED, response.getOwnershipType());
        assertEquals("MILL-2026-0001", response.getBatchCode());
    }

    @Test
    void updateEntityCopiesEditableFieldsAndKeepsServerOwnedValues() {
        MillingBatch batch = existingBatch();

        MillingBatchRequestDTO request = request();
        request.setInputPaddyWeight(new BigDecimal("1200.000"));
        request.setPaddyVariety("  MTU 1010  ");

        millingBatchMapper.updateEntity(request, batch);

        assertAmount("1200.000", batch.getInputPaddyWeight());
        assertEquals("MTU 1010", batch.getPaddyVariety());
        assertEquals("MILL-2026-0001", batch.getBatchCode());
        assertEquals(PaymentStatus.PARTIALLY_PAID, batch.getPaymentStatus());
        assertAmount("2000.00", batch.getTotalMillingCharge());
        assertEquals(batch.getFarmer().getId(), 1L);
        assertEquals(batch.getProcurement().getId(), 10L);
        assertTrue(batch.getActive());
    }

    private MillingBatchRequestDTO request() {
        MillingBatchRequestDTO request = new MillingBatchRequestDTO();
        request.setFarmerId(1L);
        request.setProcurementId(10L);
        request.setMillingType(MillingType.DIRECT_PROCUREMENT);
        request.setMillingDate(LocalDate.of(2026, 2, 10));
        request.setPaddyVariety("BPT 5204");
        request.setInputPaddyWeight(new BigDecimal("1000.000"));
        request.setHeadRiceWeight(new BigDecimal("600.000"));
        request.setBrokenRiceWeight(new BigDecimal("150.000"));
        request.setBranWeight(new BigDecimal("100.000"));
        request.setHuskWeight(new BigDecimal("100.000"));
        request.setMillingChargePerKg(new BigDecimal("2.00"));
        request.setPaidAmount(new BigDecimal("500.00"));
        request.setNotes("Morning shift");
        return request;
    }

    private MillingBatch existingBatch() {
        Farmer farmer = new Farmer();
        farmer.setId(1L);
        farmer.setFarmerCode("FRM000001");
        farmer.setFullName("Ravi Kumar");
        farmer.setPhoneNumber("9876543210");
        farmer.setActive(true);

        Procurement procurement = new Procurement();
        procurement.setId(10L);
        procurement.setProcurementCode("PROC-2026-0001");
        procurement.setFarmer(farmer);
        procurement.setActive(true);

        MillingBatch batch = new MillingBatch();
        batch.setId(7L);
        batch.setBatchCode("MILL-2026-0001");
        batch.setMillingType(MillingType.DIRECT_PROCUREMENT);
        batch.setFarmer(farmer);
        batch.setProcurement(procurement);
        batch.setMillingDate(LocalDate.of(2026, 2, 10));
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
        batch.setNotes("Morning shift");
        batch.setActive(true);
        return batch;
    }

    private void assertAmount(String expected, BigDecimal actual) {
        assertEquals(0, new BigDecimal(expected).compareTo(actual),
                () -> "Expected " + expected + " but was " + actual);
    }
}
