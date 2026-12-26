package com.ricemill.management.farmer.repository;

import com.ricemill.management.farmer.entity.Farmer;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface FarmerRepository extends JpaRepository<Farmer, Long> {

    Optional<Farmer> findByFarmerCode(String farmerCode);

    Optional<Farmer> findByPhoneNumber(String phoneNumber);

    Optional<Farmer> findTopByOrderByIdDesc();

    boolean existsByFarmerCode(String farmerCode);

    boolean existsByPhoneNumber(String phoneNumber);

    boolean existsByPhoneNumberAndIdNot(String phoneNumber, Long id);

    List<Farmer> findByFullNameContainingIgnoreCase(String fullName);

    List<Farmer> findByActiveTrue();
}
