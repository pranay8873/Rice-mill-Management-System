package com.ricemill.management.procurement.mapper;

import com.ricemill.management.config.ModelMapperConfig;
import com.ricemill.management.farmer.entity.Farmer;
import com.ricemill.management.procurement.dto.request.ProcurementRequestDTO;
import com.ricemill.management.procurement.dto.response.ProcurementResponseDTO;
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
 * Verifies field mapping in both directions, including the farmer snapshot and the derived
 * columns that must be exposed but never accepted from a client.
 */
class ProcurementMapperTest {

    private ProcurementMapper procurementMapper;

    @BeforeEach
    void setUp() {
        ModelMapper modelMapper = new ModelMapperConfig().modelMapper();
        procurementMapper = new ProcurementMapper(modelMapper);
    }

    @Test
    void requestToEntityMapsEditableFieldsOnly() {
        Procurement procurement = procurementMapper.toEntity(request());

        assertEquals(LocalDate.of(2026, 1, 15), procurement.getProcurementDate());
        assertEquals("BPT 5204", procurement.getPaddyVariety());
        assertAmount("1000.000", procurement.getGrossWeight());
        assertAmount("200.000", procurement.getTareWeight());
        assertAmount("25.50", procurement.getPricePerKg());
        assertAmount("5000.00", procurement.getPaidAmount());
        assertEquals("AP 16 AB 1234", procurement.getVehicleNumber());
        assertEquals("First lot", procurement.getNotes());

        // Server-owned and derived fields are never taken from the request.
        assertNull(procurement.getId());
        assertNull(procurement.getProcurementCode());
        assertNull(procurement.getNetWeight());
        assertNull(procurement.getTotalAmount());
        assertNull(procurement.getBalanceAmount());
        assertNull(procurement.getPaymentStatus());
        assertNull(procurement.getFarmer());
        assertTrue(procurement.getActive());
    }

    @Test
    void entityToResponseMapsFarmerDetailsAndCalculatedFields() {
        Procurement procurement = existingProcurement();

        ProcurementResponseDTO response = procurementMapper.toResponse(procurement);

        assertEquals(7L, response.getId());
        assertEquals("PROC-2026-0001", response.getProcurementCode());
        assertEquals(1L, response.getFarmerId());
        assertEquals("Ravi Kumar", response.getFarmerName());
        assertEquals("9876543210", response.getFarmerPhoneNumber());
        assertEquals("BPT 5204", response.getPaddyVariety());
        assertAmount("1000.000", response.getGrossWeight());
        assertAmount("200.000", response.getTareWeight());
        assertAmount("800.000", response.getNetWeight());
        assertAmount("25.50", response.getPricePerKg());
        assertAmount("20400.00", response.getTotalAmount());
        assertAmount("5000.00", response.getPaidAmount());
        assertAmount("15400.00", response.getBalanceAmount());
        assertEquals(PaymentStatus.PARTIALLY_PAID, response.getPaymentStatus());
        assertEquals("AP 16 AB 1234", response.getVehicleNumber());
    }

    @Test
    void entityToResponseWithoutFarmerLeavesSnapshotEmpty() {
        Procurement procurement = existingProcurement();
        procurement.setFarmer(null);

        ProcurementResponseDTO response = procurementMapper.toResponse(procurement);

        assertNull(response.getFarmerId());
        assertNull(response.getFarmerName());
        assertNull(response.getFarmerPhoneNumber());
        assertEquals("PROC-2026-0001", response.getProcurementCode());
    }

    @Test
    void updateEntityCopiesEditableFieldsAndKeepsServerOwnedValues() {
        Procurement procurement = existingProcurement();

        ProcurementRequestDTO request = request();
        request.setGrossWeight(new BigDecimal("1200.000"));
        request.setPaddyVariety("  MTU 1010  ");

        procurementMapper.updateEntity(request, procurement);

        assertAmount("1200.000", procurement.getGrossWeight());
        assertEquals("MTU 1010", procurement.getPaddyVariety());
        assertEquals(7L, procurement.getId());
        assertEquals("PROC-2026-0001", procurement.getProcurementCode());
        assertEquals(PaymentStatus.PARTIALLY_PAID, procurement.getPaymentStatus());
        assertAmount("20400.00", procurement.getTotalAmount());
    	assertTrue(procurement.getActive());
    }

    private ProcurementRequestDTO request() {
        ProcurementRequestDTO request = new ProcurementRequestDTO();
        request.setFarmerId(1L);
        request.setProcurementDate(LocalDate.of(2026, 1, 15));
        request.setPaddyVariety("BPT 5204");
        request.setGrossWeight(new BigDecimal("1000.000"));
        request.setTareWeight(new BigDecimal("200.000"));
        request.setPricePerKg(new BigDecimal("25.50"));
        request.setPaidAmount(new BigDecimal("5000.00"));
        request.setVehicleNumber("AP 16 AB 1234");
        request.setNotes("First lot");
        return request;
    }

    private Procurement existingProcurement() {
        Farmer farmer = new Farmer();
        farmer.setId(1L);
        farmer.setFarmerCode("FRM000001");
        farmer.setFullName("Ravi Kumar");
        farmer.setPhoneNumber("9876543210");
        farmer.setActive(true);

        Procurement procurement = new Procurement();
        procurement.setId(7L);
        procurement.setProcurementCode("PROC-2026-0001");
        procurement.setFarmer(farmer);
        procurement.setProcurementDate(LocalDate.of(2026, 1, 15));
        procurement.setPaddyVariety("BPT 5204");
        procurement.setGrossWeight(new BigDecimal("1000.000"));
        procurement.setTareWeight(new BigDecimal("200.000"));
        procurement.setNetWeight(new BigDecimal("800.000"));
        procurement.setPricePerKg(new BigDecimal("25.50"));
        procurement.setTotalAmount(new BigDecimal("20400.00"));
        procurement.setPaidAmount(new BigDecimal("5000.00"));
        procurement.setBalanceAmount(new BigDecimal("15400.00"));
        procurement.setPaymentStatus(PaymentStatus.PARTIALLY_PAID);
        procurement.setVehicleNumber("AP 16 AB 1234");
        procurement.setNotes("First lot");
        procurement.setActive(true);
        return procurement;
    }

    private void assertAmount(String expected, BigDecimal actual) {
        assertEquals(0, new BigDecimal(expected).compareTo(actual),
                () -> "Expected " + expected + " but was " + actual);
    }
}
