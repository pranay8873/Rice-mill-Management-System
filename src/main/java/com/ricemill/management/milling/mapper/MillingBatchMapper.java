package com.ricemill.management.milling.mapper;

import com.ricemill.management.milling.dto.request.MillingBatchRequestDTO;
import com.ricemill.management.milling.dto.response.MillingBatchResponseDTO;
import com.ricemill.management.milling.entity.MillingBatch;
import lombok.RequiredArgsConstructor;
import org.modelmapper.ModelMapper;
import org.springframework.stereotype.Component;

/**
 * Translates between the milling batch entity and its DTOs.
 *
 * <p>Only editable request fields are mapped. Derived values (output weight, processing loss,
 * charge, balance, payment status, ownership), the generated code, the associations and all
 * timestamps are set by the service layer so a client can never supply or overwrite them.</p>
 */
@Component
@RequiredArgsConstructor
public class MillingBatchMapper {

    private final ModelMapper modelMapper;

    public MillingBatch toEntity(MillingBatchRequestDTO request) {
        MillingBatch batch = modelMapper.map(request, MillingBatch.class);
        normalize(batch);
        batch.setActive(true);
        return batch;
    }

    public MillingBatchResponseDTO toResponse(MillingBatch batch) {
        MillingBatchResponseDTO response = modelMapper.map(batch, MillingBatchResponseDTO.class);

        if (batch.getFarmer() != null) {
            response.setFarmerId(batch.getFarmer().getId());
            response.setFarmerName(batch.getFarmer().getFullName());
            response.setFarmerPhoneNumber(batch.getFarmer().getPhoneNumber());
        }
        if (batch.getProcurement() != null) {
            response.setProcurementId(batch.getProcurement().getId());
            response.setProcurementCode(batch.getProcurement().getProcurementCode());
        }
        return response;
    }

    /**
     * Copies only the editable request fields onto an existing entity. Derived and
     * server-owned values are untouched by this mapping.
     */
    public void updateEntity(MillingBatchRequestDTO request, MillingBatch batch) {
        modelMapper.map(request, batch);
        normalize(batch);
    }

    private void normalize(MillingBatch batch) {
        batch.setPaddyVariety(trimToNull(batch.getPaddyVariety()));
        batch.setNotes(trimToNull(batch.getNotes()));
    }

    private String trimToNull(String value) {
        if (value == null) {
            return null;
        }
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }
}
