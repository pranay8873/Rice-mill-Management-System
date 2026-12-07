package com.ricemill.management.procurement.mapper;

import com.ricemill.management.procurement.dto.request.ProcurementRequestDTO;
import com.ricemill.management.procurement.dto.response.ProcurementResponseDTO;
import com.ricemill.management.procurement.entity.Procurement;
import lombok.RequiredArgsConstructor;
import org.modelmapper.ModelMapper;
import org.springframework.stereotype.Component;

/**
 * Translates between the procurement entity and its DTOs.
 *
 * <p>Only editable request fields are mapped. Derived values (net weight, amounts, payment
 * status), the generated code, the farmer association and timestamps are set by the service
 * layer so they can never be supplied or overwritten by a client.</p>
 */
@Component
@RequiredArgsConstructor
public class ProcurementMapper {

    private final ModelMapper modelMapper;

    public Procurement toEntity(ProcurementRequestDTO request) {
        Procurement procurement = modelMapper.map(request, Procurement.class);
        normalize(procurement);
        procurement.setActive(true);
        return procurement;
    }

    public ProcurementResponseDTO toResponse(Procurement procurement) {
        ProcurementResponseDTO response = modelMapper.map(procurement, ProcurementResponseDTO.class);

        if (procurement.getFarmer() != null) {
            response.setFarmerId(procurement.getFarmer().getId());
            response.setFarmerName(procurement.getFarmer().getFullName());
            response.setFarmerPhoneNumber(procurement.getFarmer().getPhoneNumber());
        }
        return response;
    }

    /**
     * Copies only the editable request fields onto an existing entity. Derived and server-owned
     * values are untouched by this mapping.
     */
    public void updateEntity(ProcurementRequestDTO request, Procurement procurement) {
        modelMapper.map(request, procurement);
        normalize(procurement);
    }

    private void normalize(Procurement procurement) {
        procurement.setPaddyVariety(trimToNull(procurement.getPaddyVariety()));
        procurement.setVehicleNumber(trimToNull(procurement.getVehicleNumber()));
        procurement.setNotes(trimToNull(procurement.getNotes()));
    }

    private String trimToNull(String value) {
        if (value == null) {
            return null;
        }
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }
}
