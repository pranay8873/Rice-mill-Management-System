package com.ricemill.management.farmer.service;

import com.ricemill.management.farmer.dto.request.FarmerRequestDTO;
import com.ricemill.management.farmer.dto.response.FarmerResponseDTO;

import java.util.List;

/**
 * Business operations available for farmers. The controller depends on this abstraction rather
 * than the implementation, keeping HTTP concerns and business rules loosely coupled.
 */
public interface FarmerService {

    FarmerResponseDTO registerFarmer(FarmerRequestDTO request);

    FarmerResponseDTO getFarmerById(Long id);

    List<FarmerResponseDTO> getAllFarmers();

    FarmerResponseDTO updateFarmer(Long id, FarmerRequestDTO request);

    FarmerResponseDTO deactivateFarmer(Long id);

    FarmerResponseDTO activateFarmer(Long id);

    List<FarmerResponseDTO> searchFarmersByName(String name);

    List<FarmerResponseDTO> getActiveFarmers();
}
