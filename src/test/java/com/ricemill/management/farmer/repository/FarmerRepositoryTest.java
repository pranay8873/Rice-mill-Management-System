package com.ricemill.management.farmer.repository;

import com.ricemill.management.farmer.entity.Farmer;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.jdbc.AutoConfigureTestDatabase;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.boot.test.autoconfigure.orm.jpa.TestEntityManager;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.test.context.ActiveProfiles;

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Persistence tests against an isolated in-memory H2 database (the {@code test} profile). Real
 * queries and real unique constraints are exercised; the development MySQL database is never
 * touched and every method rolls back.
 */
@DataJpaTest
@ActiveProfiles("test")
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
class FarmerRepositoryTest {

    @Autowired
    private FarmerRepository farmerRepository;

    @Autowired
    private TestEntityManager entityManager;

    @Test
    void savePersistsFarmerAndGeneratesId() {
        Farmer saved = farmerRepository.saveAndFlush(farmer("FRM000001", "Ravi Kumar", "9876543210", true));

        assertTrue(saved.getId() != null);
        assertTrue(saved.getCreatedAt() != null);
        assertTrue(saved.getUpdatedAt() != null);
        assertTrue(saved.getActive());
    }

    @Test
    void findByIdReturnsPersistedFarmer() {
        Farmer saved = persist(farmer("FRM000001", "Ravi Kumar", "9876543210", true));

        Optional<Farmer> found = farmerRepository.findById(saved.getId());

        assertTrue(found.isPresent());
        assertEquals("Ravi Kumar", found.get().getFullName());
        assertEquals("9876543210", found.get().getPhoneNumber());
    }

    @Test
    void findByActiveTrueExcludesDeactivatedFarmers() {
        persist(farmer("FRM000001", "Ravi Kumar", "9876543210", true));
        persist(farmer("FRM000002", "Suresh Rao", "9876543211", false));

        List<Farmer> active = farmerRepository.findByActiveTrue();

        assertEquals(1, active.size());
        assertEquals("Ravi Kumar", active.getFirst().getFullName());
    }

    @Test
    void findByFullNameContainingIgnoreCaseMatchesPartialName() {
        persist(farmer("FRM000001", "Ravi Kumar", "9876543210", true));
        persist(farmer("FRM000002", "Suresh Rao", "9876543211", true));

        List<Farmer> result = farmerRepository.findByFullNameContainingIgnoreCase("ravi");

        assertEquals(1, result.size());
        assertEquals("Ravi Kumar", result.getFirst().getFullName());
    }

    @Test
    void findByFarmerCodeReturnsFarmer() {
        persist(farmer("FRM000007", "Ravi Kumar", "9876543210", true));

        Optional<Farmer> found = farmerRepository.findByFarmerCode("FRM000007");

        assertTrue(found.isPresent());
        assertEquals("Ravi Kumar", found.get().getFullName());
        assertFalse(farmerRepository.findByFarmerCode("FRM999999").isPresent());
    }

    @Test
    void existsByPhoneNumberDetectsRegisteredNumbers() {
        persist(farmer("FRM000001", "Ravi Kumar", "9876543210", true));

        assertTrue(farmerRepository.existsByPhoneNumber("9876543210"));
        assertFalse(farmerRepository.existsByPhoneNumber("9000000000"));
    }

    @Test
    void existsByPhoneNumberAndIdNotIgnoresTheSameFarmer() {
        Farmer saved = persist(farmer("FRM000001", "Ravi Kumar", "9876543210", true));

        assertFalse(farmerRepository.existsByPhoneNumberAndIdNot("9876543210", saved.getId()));
        assertTrue(farmerRepository.existsByPhoneNumberAndIdNot("9876543210", saved.getId() + 1));
    }

    @Test
    void duplicatePhoneNumberIsRejectedByTheDatabase() {
        persist(farmer("FRM000001", "Ravi Kumar", "9876543210", true));

        Farmer duplicate = farmer("FRM000002", "Suresh Rao", "9876543210", true);

        assertThrows(DataIntegrityViolationException.class,
                () -> farmerRepository.saveAndFlush(duplicate));
    }

    @Test
    void duplicateFarmerCodeIsRejectedByTheDatabase() {
        persist(farmer("FRM000001", "Ravi Kumar", "9876543210", true));

        Farmer duplicate = farmer("FRM000001", "Suresh Rao", "9876543211", true);

        assertThrows(DataIntegrityViolationException.class,
                () -> farmerRepository.saveAndFlush(duplicate));
    }

    private Farmer persist(Farmer farmer) {
        return entityManager.persistAndFlush(farmer);
    }

    private Farmer farmer(String code, String fullName, String phoneNumber, boolean active) {
        Farmer farmer = new Farmer();
        farmer.setFarmerCode(code);
        farmer.setFullName(fullName);
        farmer.setPhoneNumber(phoneNumber);
        farmer.setVillage("Kothapalli");
        farmer.setDistrict("Rajanna Sircilla");
        farmer.setState("Telangana");
        farmer.setActive(active);
        return farmer;
    }
}
