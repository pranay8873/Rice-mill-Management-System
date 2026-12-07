package com.ricemill.management.farmer.service;

import com.ricemill.management.common.exception.DuplicatePhoneNumberException;
import com.ricemill.management.common.exception.ResourceNotFoundException;
import com.ricemill.management.config.ModelMapperConfig;
import com.ricemill.management.farmer.dto.request.FarmerRequestDTO;
import com.ricemill.management.farmer.dto.response.FarmerResponseDTO;
import com.ricemill.management.farmer.entity.Farmer;
import com.ricemill.management.farmer.mapper.FarmerMapper;
import com.ricemill.management.farmer.repository.FarmerRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.modelmapper.ModelMapper;

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class FarmerServiceImplTest {

    @Mock
    private FarmerRepository farmerRepository;

    private FarmerService farmerService;

    @BeforeEach
    void setUp() {
        ModelMapper modelMapper = new ModelMapperConfig().modelMapper();
        farmerService = new FarmerServiceImpl(farmerRepository, new FarmerMapper(modelMapper));
    }

    @Test
    void registerFarmerSavesAndGeneratesCode() {
        when(farmerRepository.existsByPhoneNumber("9876543210")).thenReturn(false);
        when(farmerRepository.findTopByOrderByIdDesc())
                .thenReturn(Optional.of(existingFarmer(1L, "FRM000001", true)));
        when(farmerRepository.existsByFarmerCode("FRM000002")).thenReturn(false);
        when(farmerRepository.save(any(Farmer.class)))
                .thenAnswer(invocation -> {
                    Farmer farmer = invocation.getArgument(0);
                    farmer.setId(2L);
                    return farmer;
                });

        FarmerResponseDTO response = farmerService.registerFarmer(request("Ravi Kumar", "9876543210"));

        assertEquals(2L, response.getId());
        assertEquals("FRM000002", response.getFarmerCode());
        assertEquals("Ravi Kumar", response.getFullName());
        assertEquals("9876543210", response.getPhoneNumber());
        assertTrue(response.getActive());

        ArgumentCaptor<Farmer> captor = ArgumentCaptor.forClass(Farmer.class);
        verify(farmerRepository).save(captor.capture());
        assertEquals("FRM000002", captor.getValue().getFarmerCode());
        assertTrue(captor.getValue().getActive());
    }

    @Test
    void registerFarmerRejectsDuplicatePhoneNumber() {
        when(farmerRepository.existsByPhoneNumber("9876543210")).thenReturn(true);

        FarmerRequestDTO request = request("Ravi Kumar", "9876543210");

        DuplicatePhoneNumberException ex = assertThrows(DuplicatePhoneNumberException.class,
                () -> farmerService.registerFarmer(request));
        assertTrue(ex.getMessage().contains("9876543210"));
        verify(farmerRepository, never()).save(any(Farmer.class));
    }

    @Test
    void farmerCodeGenerationSkipsCodesAlreadyTaken() {
        when(farmerRepository.existsByPhoneNumber("9876543210")).thenReturn(false);
        when(farmerRepository.findTopByOrderByIdDesc())
                .thenReturn(Optional.of(existingFarmer(4L, "FRM000004", true)));
        when(farmerRepository.existsByFarmerCode("FRM000005")).thenReturn(true);
        when(farmerRepository.existsByFarmerCode("FRM000006")).thenReturn(false);
        when(farmerRepository.save(any(Farmer.class))).thenAnswer(invocation -> invocation.getArgument(0));

        FarmerResponseDTO response = farmerService.registerFarmer(request("Ravi Kumar", "9876543210"));

        assertEquals("FRM000006", response.getFarmerCode());
    }

    @Test
    void getFarmerByIdReturnsFarmer() {
        when(farmerRepository.findById(1L)).thenReturn(Optional.of(existingFarmer(1L, "FRM000001", true)));

        FarmerResponseDTO response = farmerService.getFarmerById(1L);

        assertEquals(1L, response.getId());
        assertEquals("Ravi Kumar", response.getFullName());
        assertTrue(response.getActive());
    }

    @Test
    void getFarmerByIdReportsMissingFarmer() {
        when(farmerRepository.findById(99L)).thenReturn(Optional.empty());

        ResourceNotFoundException ex = assertThrows(ResourceNotFoundException.class,
                () -> farmerService.getFarmerById(99L));

        assertTrue(ex.getMessage().contains("Farmer not found"));
    }

    @Test
    void getAllFarmersReturnsEveryFarmer() {
        when(farmerRepository.findAll()).thenReturn(List.of(
                existingFarmer(1L, "FRM000001", true),
                existingFarmer(2L, "FRM000002", false)));

        List<FarmerResponseDTO> farmers = farmerService.getAllFarmers();

        assertEquals(2, farmers.size());
        assertEquals("FRM000001", farmers.get(0).getFarmerCode());
        assertFalse(farmers.get(1).getActive());
    }

    @Test
    void getActiveFarmersExcludesInactiveFarmers() {
        when(farmerRepository.findByActiveTrue())
                .thenReturn(List.of(existingFarmer(1L, "FRM000001", true)));

        List<FarmerResponseDTO> farmers = farmerService.getActiveFarmers();

        assertEquals(1, farmers.size());
        assertTrue(farmers.getFirst().getActive());
    }

    @Test
    void updateFarmerUpdatesEditableFields() {
        Farmer existing = existingFarmer(1L, "FRM000001", true);
        when(farmerRepository.findById(1L)).thenReturn(Optional.of(existing));
        when(farmerRepository.existsByPhoneNumberAndIdNot("9876511111", 1L)).thenReturn(false);
        when(farmerRepository.saveAndFlush(any(Farmer.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        FarmerRequestDTO request = request("Ravi Kumar Reddy", "9876511111");
        FarmerResponseDTO response = farmerService.updateFarmer(1L, request);

        assertEquals("Ravi Kumar Reddy", response.getFullName());
        assertEquals("9876511111", response.getPhoneNumber());
        assertEquals("FRM000001", response.getFarmerCode());
    }

    @Test
    void updateFarmerRejectsPhoneNumberOwnedByAnotherFarmer() {
        when(farmerRepository.findById(1L)).thenReturn(Optional.of(existingFarmer(1L, "FRM000001", true)));
        when(farmerRepository.existsByPhoneNumberAndIdNot("9876543210", 1L)).thenReturn(true);

        FarmerRequestDTO request = request("Ravi Kumar", "9876543210");

        assertThrows(DuplicatePhoneNumberException.class,
                () -> farmerService.updateFarmer(1L, request));
        verify(farmerRepository, never()).saveAndFlush(any(Farmer.class));
    }

    @Test
    void updateMissingFarmerIsReported() {
        when(farmerRepository.findById(99L)).thenReturn(Optional.empty());

        assertThrows(ResourceNotFoundException.class,
                () -> farmerService.updateFarmer(99L, request("Ravi Kumar", "9876543210")));
    }

    @Test
    void deactivateFarmerSoftDeletes() {
        Farmer existing = existingFarmer(1L, "FRM000001", true);
        when(farmerRepository.findById(1L)).thenReturn(Optional.of(existing));
        when(farmerRepository.saveAndFlush(any(Farmer.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        FarmerResponseDTO response = farmerService.deactivateFarmer(1L);

        assertFalse(response.getActive());
        assertFalse(existing.getActive());
        verify(farmerRepository, never()).delete(any(Farmer.class));
        verify(farmerRepository, never()).deleteById(anyLong());
    }

    @Test
    void inactiveFarmerRemainsReadableButIsMarkedInactive() {
        when(farmerRepository.findById(2L)).thenReturn(Optional.of(existingFarmer(2L, "FRM000002", false)));

        FarmerResponseDTO response = farmerService.getFarmerById(2L);

        assertFalse(response.getActive());
        assertNotNull(response.getFarmerCode());
    }

    @Test
    void searchFarmersByNameReturnsMatches() {
        when(farmerRepository.findByFullNameContainingIgnoreCase("Ravi"))
                .thenReturn(List.of(existingFarmer(1L, "FRM000001", true)));

        List<FarmerResponseDTO> farmers = farmerService.searchFarmersByName(" Ravi ");

        assertEquals(1, farmers.size());
        assertEquals("Ravi Kumar", farmers.getFirst().getFullName());
    }

    @Test
    void searchWithBlankNameIsRejected() {
        IllegalArgumentException ex = assertThrows(IllegalArgumentException.class,
                () -> farmerService.searchFarmersByName("  "));

        assertEquals("Search name must not be blank", ex.getMessage());
    }

    private FarmerRequestDTO request(String fullName, String phoneNumber) {
        FarmerRequestDTO request = new FarmerRequestDTO();
        request.setFullName(fullName);
        request.setPhoneNumber(phoneNumber);
        request.setVillage("Kothapalli");
        request.setMandal("Rajanna Sircilla");
        request.setDistrict("Rajanna Sircilla");
        request.setState("Telangana");
        request.setPinCode("505301");
        return request;
    }

    private Farmer existingFarmer(Long id, String code, boolean active) {
        Farmer farmer = new Farmer();
        farmer.setId(id);
        farmer.setFarmerCode(code);
        farmer.setFullName("Ravi Kumar");
        farmer.setPhoneNumber("9876543210");
        farmer.setVillage("Kothapalli");
        farmer.setDistrict("Rajanna Sircilla");
        farmer.setState("Telangana");
        farmer.setActive(active);
        return farmer;
    }
}
