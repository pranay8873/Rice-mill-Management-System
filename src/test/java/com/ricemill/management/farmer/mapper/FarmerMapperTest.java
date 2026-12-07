package com.ricemill.management.farmer.mapper;

import com.ricemill.management.config.ModelMapperConfig;
import com.ricemill.management.farmer.dto.request.FarmerRequestDTO;
import com.ricemill.management.farmer.dto.response.FarmerResponseDTO;
import com.ricemill.management.farmer.entity.Farmer;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.modelmapper.ModelMapper;

import java.time.LocalDateTime;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Verifies that the mapper copies exactly the editable fields and never lets a client supply
 * server-owned values such as the id, farmer code, timestamps or active flag.
 */
class FarmerMapperTest {

    private FarmerMapper farmerMapper;

    @BeforeEach
    void setUp() {
        ModelMapper modelMapper = new ModelMapperConfig().modelMapper();
        farmerMapper = new FarmerMapper(modelMapper);
    }

    @Test
    void requestToEntityMapsEveryEditableField() {
        Farmer farmer = farmerMapper.toEntity(request());

        assertEquals("Ravi Kumar", farmer.getFullName());
        assertEquals("9876543210", farmer.getPhoneNumber());
        assertEquals("9876500000", farmer.getAlternatePhoneNumber());
        assertEquals("Kothapalli", farmer.getVillage());
        assertEquals("Rajanna Sircilla", farmer.getMandal());
        assertEquals("Rajanna Sircilla", farmer.getDistrict());
        assertEquals("Telangana", farmer.getState());
        assertEquals("505301", farmer.getPinCode());
    }

    @Test
    void requestToEntityNeverCarriesServerOwnedValues() {
        Farmer farmer = farmerMapper.toEntity(request());

        assertNull(farmer.getId());
        assertNull(farmer.getFarmerCode());
        assertNull(farmer.getCreatedAt());
        assertNull(farmer.getUpdatedAt());
        assertTrue(farmer.getActive());
    }

    @Test
    void requestToEntityTrimsWhitespace() {
        FarmerRequestDTO request = request();
        request.setFullName("  Ravi Kumar  ");
        request.setVillage("   ");

        Farmer farmer = farmerMapper.toEntity(request);

        assertEquals("Ravi Kumar", farmer.getFullName());
        assertNull(farmer.getVillage());
    }

    @Test
    void entityToResponseMapsEveryField() {
        Farmer farmer = existingFarmer();

        FarmerResponseDTO response = farmerMapper.toResponse(farmer);

        assertEquals(5L, response.getId());
        assertEquals("FRM000005", response.getFarmerCode());
        assertEquals("Ravi Kumar", response.getFullName());
        assertEquals("9876543210", response.getPhoneNumber());
        assertEquals("9876500000", response.getAlternatePhoneNumber());
        assertEquals("Kothapalli", response.getVillage());
        assertEquals("Rajanna Sircilla", response.getMandal());
        assertEquals("Rajanna Sircilla", response.getDistrict());
        assertEquals("Telangana", response.getState());
        assertEquals("505301", response.getPinCode());
        assertEquals(farmer.getCreatedAt(), response.getCreatedAt());
        assertEquals(farmer.getUpdatedAt(), response.getUpdatedAt());
        assertTrue(response.getActive());
    }

    @Test
    void updateEntityLeavesServerOwnedValuesUntouched() {
        Farmer farmer = existingFarmer();
        LocalDateTime createdAt = farmer.getCreatedAt();

        FarmerRequestDTO request = request();
        request.setFullName("Ravi Kumar Reddy");
        request.setPhoneNumber("9876511111");

        farmerMapper.updateEntity(request, farmer);

        assertEquals(5L, farmer.getId());
        assertEquals("FRM000005", farmer.getFarmerCode());
        assertEquals(createdAt, farmer.getCreatedAt());
        assertTrue(farmer.getActive());
        assertEquals("Ravi Kumar Reddy", farmer.getFullName());
        assertEquals("9876511111", farmer.getPhoneNumber());
        assertEquals("Kothapalli", farmer.getVillage());
    }

    private FarmerRequestDTO request() {
        FarmerRequestDTO request = new FarmerRequestDTO();
        request.setFullName("Ravi Kumar");
        request.setPhoneNumber("9876543210");
        request.setAlternatePhoneNumber("9876500000");
        request.setVillage("Kothapalli");
        request.setMandal("Rajanna Sircilla");
        request.setDistrict("Rajanna Sircilla");
        request.setState("Telangana");
        request.setPinCode("505301");
        return request;
    }

    private Farmer existingFarmer() {
        Farmer farmer = new Farmer();
        farmer.setId(5L);
        farmer.setFarmerCode("FRM000005");
        farmer.setFullName("Ravi Kumar");
        farmer.setPhoneNumber("9876543210");
        farmer.setAlternatePhoneNumber("9876500000");
        farmer.setVillage("Kothapalli");
        farmer.setMandal("Rajanna Sircilla");
        farmer.setDistrict("Rajanna Sircilla");
        farmer.setState("Telangana");
        farmer.setPinCode("505301");
        farmer.setCreatedAt(LocalDateTime.of(2026, 1, 10, 9, 0));
        farmer.setUpdatedAt(LocalDateTime.of(2026, 1, 10, 9, 0));
        farmer.setActive(true);
        return farmer;
    }
}
