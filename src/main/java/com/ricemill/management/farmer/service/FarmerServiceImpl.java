package com.ricemill.management.farmer.service;

import com.ricemill.management.common.exception.DuplicatePhoneNumberException;
import com.ricemill.management.common.exception.ResourceNotFoundException;
import com.ricemill.management.farmer.dto.request.FarmerRequestDTO;
import com.ricemill.management.farmer.dto.response.FarmerResponseDTO;
import com.ricemill.management.farmer.entity.Farmer;
import com.ricemill.management.farmer.mapper.FarmerMapper;
import com.ricemill.management.farmer.repository.FarmerRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class FarmerServiceImpl implements FarmerService {

    private static final String FARMER_CODE_PREFIX = "FRM";
    private static final String FARMER_RESOURCE = "Farmer";

    private final FarmerRepository farmerRepository;
    private final FarmerMapper farmerMapper;

    @Override
    @Transactional
    public FarmerResponseDTO registerFarmer(FarmerRequestDTO request) {
        if (farmerRepository.existsByPhoneNumber(request.getPhoneNumber())) {
            throw new DuplicatePhoneNumberException(request.getPhoneNumber());
        }

        Farmer farmer = farmerMapper.toEntity(request);
        farmer.setFarmerCode(generateFarmerCode());

        Farmer savedFarmer = farmerRepository.save(farmer);
        return farmerMapper.toResponse(savedFarmer);
    }

    @Override
    public FarmerResponseDTO getFarmerById(Long id) {
        return farmerMapper.toResponse(findFarmerById(id));
    }

    @Override
    public List<FarmerResponseDTO> getAllFarmers() {
        return farmerRepository.findAll().stream()
                .map(farmerMapper::toResponse)
                .toList();
    }

    @Override
    @Transactional
    public FarmerResponseDTO updateFarmer(Long id, FarmerRequestDTO request) {
        Farmer farmer = findFarmerById(id);

        if (farmerRepository.existsByPhoneNumberAndIdNot(request.getPhoneNumber(), id)) {
            throw new DuplicatePhoneNumberException(request.getPhoneNumber());
        }

        // id, farmerCode, timestamps and active state are not present in the request DTO, so they
        // remain untouched by this mapping.
        farmerMapper.updateEntity(request, farmer);

        // Flush so @PreUpdate refreshes updatedAt before it is mapped into the response.
        return farmerMapper.toResponse(farmerRepository.saveAndFlush(farmer));
    }

    @Override
    @Transactional
    public FarmerResponseDTO deactivateFarmer(Long id) {
        Farmer farmer = findFarmerById(id);
        farmer.setActive(false);

        return farmerMapper.toResponse(farmerRepository.saveAndFlush(farmer));
    }

    @Override
    @Transactional
    public FarmerResponseDTO activateFarmer(Long id) {
        Farmer farmer = findFarmerById(id);
        if (Boolean.TRUE.equals(farmer.getActive())) {
            throw new IllegalStateException("Farmer is already active");
        }
        farmer.setActive(true);

        return farmerMapper.toResponse(farmerRepository.saveAndFlush(farmer));
    }

    @Override
    public List<FarmerResponseDTO> searchFarmersByName(String name) {
        if (name == null || name.isBlank()) {
            throw new IllegalArgumentException("Search name must not be blank");
        }

        return farmerRepository.findByFullNameContainingIgnoreCase(name.trim()).stream()
                .map(farmerMapper::toResponse)
                .toList();
    }

    @Override
    public List<FarmerResponseDTO> getActiveFarmers() {
        return farmerRepository.findByActiveTrue().stream()
                .map(farmerMapper::toResponse)
                .toList();
    }

    private Farmer findFarmerById(Long id) {
        return farmerRepository.findById(id)
                .orElseThrow(() -> ResourceNotFoundException.of(FARMER_RESOURCE, "id", id));
    }

    /**
     * Produces the next sequential code, e.g. {@code FRM000001}. The loop protects against gaps
     * left by failed transactions; the unique database constraint remains the final guarantee.
     */
    private String generateFarmerCode() {
        long sequence = farmerRepository.findTopByOrderByIdDesc()
                .map(farmer -> farmer.getId() + 1)
                .orElse(1L);

        String candidate = formatFarmerCode(sequence);
        while (farmerRepository.existsByFarmerCode(candidate)) {
            sequence++;
            candidate = formatFarmerCode(sequence);
        }
        return candidate;
    }

    private String formatFarmerCode(long sequence) {
        return FARMER_CODE_PREFIX + "%06d".formatted(sequence);
    }
}
