package com.ricemill.management.procurement.repository;

import com.ricemill.management.farmer.entity.Farmer;
import com.ricemill.management.farmer.repository.FarmerRepository;
import com.ricemill.management.procurement.entity.Procurement;
import com.ricemill.management.procurement.enums.PaymentStatus;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.jdbc.AutoConfigureTestDatabase;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.test.context.ActiveProfiles;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Persistence tests against the isolated H2 test database. Real derived queries, date ranges and
 * aggregate sums are executed; nothing touches the development MySQL schema.
 */
@DataJpaTest
@ActiveProfiles("test")
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
class ProcurementRepositoryTest {

    @Autowired
    private ProcurementRepository procurementRepository;

    @Autowired
    private FarmerRepository farmerRepository;

    private Farmer farmer;
    private Farmer otherFarmer;

    @BeforeEach
    void setUp() {
        farmer = farmerRepository.saveAndFlush(farmer("FRM000001", "Ravi Kumar", "9876543210"));
        otherFarmer = farmerRepository.saveAndFlush(farmer("FRM000002", "Suresh Rao", "9876543211"));
    }

    @Test
    void savePersistsProcurementWithCodeAndDerivedColumns() {
        Procurement saved = procurementRepository.saveAndFlush(
                procurement("PROC-2026-0001", farmer, LocalDate.of(2026, 1, 15), true));

        assertTrue(saved.getId() != null);
        assertTrue(saved.getCreatedAt() != null);
        assertTrue(saved.getUpdatedAt() != null);
        assertAmount("800.000", saved.getNetWeight());
        assertAmount("20400.00", saved.getTotalAmount());
        assertEquals(PaymentStatus.PARTIALLY_PAID, saved.getPaymentStatus());
    }

    @Test
    void findByProcurementCodeReturnsRecord() {
        procurementRepository.saveAndFlush(
                procurement("PROC-2026-0001", farmer, LocalDate.of(2026, 1, 15), true));

        Optional<Procurement> found = procurementRepository.findByProcurementCode("PROC-2026-0001");

        assertTrue(found.isPresent());
        assertEquals("Ravi Kumar", found.get().getFarmer().getFullName());
        assertFalse(procurementRepository.findByProcurementCode("PROC-2099-9999").isPresent());
    }

    @Test
    void findByIdAndActiveTrueExcludesSoftDeletedRecords() {
        Procurement active = procurementRepository.saveAndFlush(
                procurement("PROC-2026-0001", farmer, LocalDate.of(2026, 1, 15), true));
        Procurement inactive = procurementRepository.saveAndFlush(
                procurement("PROC-2026-0002", farmer, LocalDate.of(2026, 1, 16), false));

        assertTrue(procurementRepository.findByIdAndActiveTrue(active.getId()).isPresent());
        assertFalse(procurementRepository.findByIdAndActiveTrue(inactive.getId()).isPresent());
    }

    @Test
    void findByActiveTrueReturnsOnlyActiveRecords() {
        procurementRepository.saveAndFlush(procurement("PROC-2026-0001", farmer, LocalDate.of(2026, 1, 15), true));
        procurementRepository.saveAndFlush(procurement("PROC-2026-0002", farmer, LocalDate.of(2026, 1, 16), false));

        List<Procurement> active = procurementRepository.findByActiveTrue();

        assertEquals(1, active.size());
        assertEquals("PROC-2026-0001", active.getFirst().getProcurementCode());
    }

    @Test
    void findByFarmerIdAndActiveTrueFiltersByFarmer() {
        procurementRepository.saveAndFlush(procurement("PROC-2026-0001", farmer, LocalDate.of(2026, 1, 15), true));
        procurementRepository.saveAndFlush(procurement("PROC-2026-0002", otherFarmer, LocalDate.of(2026, 1, 15), true));

        List<Procurement> result = procurementRepository.findByFarmerIdAndActiveTrue(farmer.getId());

        assertEquals(1, result.size());
        assertEquals(farmer.getId(), result.getFirst().getFarmer().getId());
    }

    @Test
    void findByFarmerFullNameContainingIgnoreCaseMatchesPartialName() {
        procurementRepository.saveAndFlush(procurement("PROC-2026-0001", farmer, LocalDate.of(2026, 1, 15), true));
        procurementRepository.saveAndFlush(procurement("PROC-2026-0002", otherFarmer, LocalDate.of(2026, 1, 15), true));

        List<Procurement> result = procurementRepository
                .findByFarmerFullNameContainingIgnoreCaseAndActiveTrue("ravi");

        assertEquals(1, result.size());
        assertEquals("Ravi Kumar", result.getFirst().getFarmer().getFullName());
    }

    @Test
    void findByProcurementDateBetweenReturnsOnlyRecordsInsideTheRange() {
        procurementRepository.saveAndFlush(procurement("PROC-2026-0001", farmer, LocalDate.of(2026, 1, 10), true));
        procurementRepository.saveAndFlush(procurement("PROC-2026-0002", farmer, LocalDate.of(2026, 2, 10), true));

        List<Procurement> result = procurementRepository
                .findByProcurementDateBetweenAndActiveTrue(LocalDate.of(2026, 1, 1), LocalDate.of(2026, 1, 31));

        assertEquals(1, result.size());
        assertEquals("PROC-2026-0001", result.getFirst().getProcurementCode());
    }

    @Test
    void aggregatesSumNetWeightAndPurchaseAmountForActiveRecords() {
        procurementRepository.saveAndFlush(procurement("PROC-2026-0001", farmer, LocalDate.of(2026, 1, 10), true));
        procurementRepository.saveAndFlush(procurement("PROC-2026-0002", farmer, LocalDate.of(2026, 1, 20), true));
        procurementRepository.saveAndFlush(procurement("PROC-2026-0003", farmer, LocalDate.of(2026, 1, 25), false));

        assertAmount("1600.000", procurementRepository.sumNetWeightByFarmerId(farmer.getId()));
        assertAmount("40800.00", procurementRepository.sumTotalAmountByFarmerId(farmer.getId()));
        assertAmount("10000.00", procurementRepository.sumPaidAmountByFarmerId(farmer.getId()));
        assertEquals(2L, procurementRepository.countByFarmerIdAndActiveTrue(farmer.getId()));
    }

    @Test
    void aggregatesForFarmerWithoutProcurementsAreZero() {
        assertAmount("0", procurementRepository.sumNetWeightByFarmerId(otherFarmer.getId()));
        assertAmount("0", procurementRepository.sumTotalAmountByFarmerId(otherFarmer.getId()));
        assertEquals(0L, procurementRepository.countByFarmerIdAndActiveTrue(otherFarmer.getId()));
    }

    @Test
    void findTopByProcurementCodeStartingWithReturnsHighestSequence() {
        procurementRepository.saveAndFlush(procurement("PROC-2026-0001", farmer, LocalDate.of(2026, 1, 10), true));
        procurementRepository.saveAndFlush(procurement("PROC-2026-0002", farmer, LocalDate.of(2026, 1, 11), true));

        Optional<Procurement> latest = procurementRepository
                .findTopByProcurementCodeStartingWithOrderByProcurementCodeDesc("PROC-2026-");

        assertTrue(latest.isPresent());
        assertEquals("PROC-2026-0002", latest.get().getProcurementCode());
    }

    private Farmer farmer(String code, String fullName, String phoneNumber) {
        Farmer entity = new Farmer();
        entity.setFarmerCode(code);
        entity.setFullName(fullName);
        entity.setPhoneNumber(phoneNumber);
        entity.setVillage("Kothapalli");
        entity.setDistrict("Rajanna Sircilla");
        entity.setState("Telangana");
        entity.setActive(true);
        return entity;
    }

    private Procurement procurement(String code, Farmer owner, LocalDate date, boolean active) {
        Procurement procurement = new Procurement();
        procurement.setProcurementCode(code);
        procurement.setFarmer(owner);
        procurement.setProcurementDate(date);
        procurement.setPaddyVariety("BPT 5204");
        procurement.setGrossWeight(new BigDecimal("1000.000"));
        procurement.setTareWeight(new BigDecimal("200.000"));
        procurement.setNetWeight(new BigDecimal("800.000"));
        procurement.setPricePerKg(new BigDecimal("25.50"));
        procurement.setTotalAmount(new BigDecimal("20400.00"));
        procurement.setPaidAmount(new BigDecimal("5000.00"));
        procurement.setBalanceAmount(new BigDecimal("15400.00"));
        procurement.setPaymentStatus(PaymentStatus.PARTIALLY_PAID);
        procurement.setActive(active);
        return procurement;
    }

    private void assertAmount(String expected, BigDecimal actual) {
        assertEquals(0, new BigDecimal(expected).compareTo(actual),
                () -> "Expected " + expected + " but was " + actual);
    }
}
