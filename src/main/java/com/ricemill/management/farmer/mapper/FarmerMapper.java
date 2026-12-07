package com.ricemill.management.farmer.mapper;

import com.ricemill.management.farmer.dto.request.FarmerRequestDTO;
import com.ricemill.management.farmer.dto.response.FarmerResponseDTO;
import com.ricemill.management.farmer.entity.Farmer;
import lombok.RequiredArgsConstructor;
import org.modelmapper.ModelMapper;
import org.springframework.stereotype.Component;

/**
 * Translates between the farmer entity and its DTOs.
 *
 * <p>Keeping this logic in one place means the service layer never deals with HTTP or persistence
 * details of mapping, and the API contract can evolve without touching business rules.</p>
 */
@Component
@RequiredArgsConstructor
public class FarmerMapper {

    private final ModelMapper modelMapper;

    public Farmer toEntity(FarmerRequestDTO request) {
        Farmer farmer = modelMapper.map(request, Farmer.class);
        normalize(farmer);
        farmer.setActive(true);
        return farmer;
    }

    public FarmerResponseDTO toResponse(Farmer farmer) {
        return modelMapper.map(farmer, FarmerResponseDTO.class);
    }

    /**
     * Copies only the editable request fields onto an existing entity. Because
     * {@link FarmerRequestDTO} has no id/farmerCode, those server-owned values cannot be
     * overwritten by this mapping.
     */
    public void updateEntity(FarmerRequestDTO request, Farmer farmer) {
        modelMapper.map(request, farmer);
        normalize(farmer);
    }

    private void normalize(Farmer farmer) {
        farmer.setFullName(trimToNull(farmer.getFullName()));
        farmer.setPhoneNumber(trimToNull(farmer.getPhoneNumber()));
        farmer.setAlternatePhoneNumber(trimToNull(farmer.getAlternatePhoneNumber()));
        farmer.setVillage(trimToNull(farmer.getVillage()));
        farmer.setMandal(trimToNull(farmer.getMandal()));
        farmer.setDistrict(trimToNull(farmer.getDistrict()));
        farmer.setState(trimToNull(farmer.getState()));
        farmer.setPinCode(trimToNull(farmer.getPinCode()));
    }

    private String trimToNull(String value) {
        if (value == null) {
            return null;
        }
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }
}
