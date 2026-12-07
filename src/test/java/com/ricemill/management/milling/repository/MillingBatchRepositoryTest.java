package com.ricemill.management.milling.repository;

import com.ricemill.management.farmer.entity.Farmer;
import com.ricemill.management.farmer.repository.FarmerRepository;
import com.ricemill.management.milling.entity.MillingBatch;
import com.ricemill.management.milling.enums.MillingType;
import com.ricemill.management.milling.enums.OwnershipType;
import com.ricemill.management.procurement.entity.Procurement;
import com.ricemill.management.procurement.enums.PaymentStatus;
import com.ricemill.management.procurement.repository.ProcurementRepository;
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
 * Persistence tests against the isolated H2 test database. Real derived queries, aggregates and
 * remaining-weight calculations are executed against actual rows.
 */
@DataJpaTest
@ActiveProfiles("test")
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
class MillingBatchRepositoryTest {

    @Autowired
    private MillingBatchRepository millingBatchRepository;

    @Autowired
    private FarmerRepository farmerRepository;

    @Autowired
    private ProcurementRepository procurementRepository;

    private Farmer farmer;
    private Farmer otherFarmer;
    private Procurement procurement;

    @BeforeEach
    void setUp() {
        farmer = farmerRepository.saveAndFlush(farmer("FRM000001", "Ravi Kumar", "9876543210"));
        otherFarmer = farmerRepository.saveAndFlush(farmer("FRM000002", "Suresh Rao", "9876543211"));
        procurement = procurementRepository.saveAndFlush(
                procurement("PROC-2026-0001", farmer, new BigDecimal("1000.000")));
    }

    @Test
    void savePersistsBatchWithDerivedColumns() {
        MillingBatch saved = millingBatchRepository.saveAndFlush(
                batch("MILL-2026-0001", farmer, procurement, MillingType.DIRECT_PROCUREMENT,
                        LocalDate.of(2026, 2, 10), true));

        assertTrue(saved.getId() != null);
        assertTrue(saved.getCreatedAt() != null);
        assertTrue(saved.getUpdatedAt() != null);
        assertAmount("950.000", saved.getTotalOutputWeight());
        assertAmount("50.000", saved.getProcessingLossWeight());
        assertAmount("2000.00", saved.getTotalMillingCharge());
        assertEquals(OwnershipType.MILL_OWNED, saved.getOwnershipType());
    }

    @Test
    void findByBatchCodeReturnsRecord() {
        millingBatchRepository.saveAndFlush(
                batch("MILL-2026-0001", farmer, procurement, MillingType.DIRECT_PROCUREMENT,
                        LocalDate.of(2026, 2, 10), true));

        Optional<MillingBatch> found = millingBatchRepository.findByBatchCode("MILL-2026-0001");

        assertTrue(found.isPresent());
        assertEquals("Ravi Kumar", found.get().getFarmer().getFullName());
        assertFalse(millingBatchRepository.findByBatchCode("MILL-2099-9999").isPresent());
    }

    @Test
    void findByIdAndActiveTrueExcludesSoftDeletedBatches() {
        MillingBatch active = millingBatchRepository.saveAndFlush(
                batch("MILL-2026-0001", farmer, procurement, MillingType.DIRECT_PROCUREMENT,
                        LocalDate.of(2026, 2, 10), true));
        MillingBatch inactive = millingBatchRepository.saveAndFlush(
                batch("MILL-2026-0002", farmer, null, MillingType.CUSTOM_MILLING,
                        LocalDate.of(2026, 2, 11), false));

        assertTrue(millingBatchRepository.findByIdAndActiveTrue(active.getId()).isPresent());
        assertFalse(millingBatchRepository.findByIdAndActiveTrue(inactive.getId()).isPresent());
    }

    @Test
    void findByActiveTrueReturnsOnlyActiveBatches() {
        millingBatchRepository.saveAndFlush(
                batch("MILL-2026-0001", farmer, procurement, MillingType.DIRECT_PROCUREMENT,
                        LocalDate.of(2026, 2, 10), true));
        millingBatchRepository.saveAndFlush(
                batch("MILL-2026-0002", farmer, null, MillingType.CUSTOM_MILLING,
                        LocalDate.of(2026, 2, 11), false));

        List<MillingBatch> active = millingBatchRepository.findByActiveTrue();

        assertEquals(1, active.size());
        assertEquals("MILL-2026-0001", active.getFirst().getBatchCode());
    }

    @Test
    void findByFarmerIdAndActiveTrueFiltersByFarmer() {
        millingBatchRepository.saveAndFlush(
                batch("MILL-2026-0001", farmer, procurement, MillingType.DIRECT_PROCUREMENT,
                        LocalDate.of(2026, 2, 10), true));
        millingBatchRepository.saveAndFlush(
                batch("MILL-2026-0002", otherFarmer, null, MillingType.CUSTOM_MILLING,
                        LocalDate.of(2026, 2, 10), true));

        List<MillingBatch> result = millingBatchRepository.findByFarmerIdAndActiveTrue(farmer.getId());

        assertEquals(1, result.size());
        assertEquals(farmer.getId(), result.getFirst().getFarmer().getId());
    }

    @Test
    void findByProcurementIdAndActiveTrueFiltersByProcurement() {
        millingBatchRepository.saveAndFlush(
                batch("MILL-2026-0001", farmer, procurement, MillingType.DIRECT_PROCUREMENT,
                        LocalDate.of(2026, 2, 10), true));
        millingBatchRepository.saveAndFlush(
                batch("MILL-2026-0002", farmer, null, MillingType.CUSTOM_MILLING,
                        LocalDate.of(2026, 2, 10), true));

        List<MillingBatch> result = millingBatchRepository
                .findByProcurementIdAndActiveTrue(procurement.getId());

        assertEquals(1, result.size());
        assertEquals("PROC-2026-0001", result.getFirst().getProcurement().getProcurementCode());
    }

    @Test
    void findByMillingDateBetweenReturnsOnlyBatchesInsideTheRange() {
        millingBatchRepository.saveAndFlush(
                batch("MILL-2026-0001", farmer, procurement, MillingType.DIRECT_PROCUREMENT,
                        LocalDate.of(2026, 2, 10), true));
        millingBatchRepository.saveAndFlush(
                batch("MILL-2026-0002", farmer, null, MillingType.CUSTOM_MILLING,
                        LocalDate.of(2026, 3, 10), true));

        List<MillingBatch> result = millingBatchRepository
                .findByMillingDateBetweenAndActiveTrue(LocalDate.of(2026, 2, 1), LocalDate.of(2026, 2, 28));

        assertEquals(1, result.size());
        assertEquals("MILL-2026-0001", result.getFirst().getBatchCode());
    }

    @Test
    void findByFarmerFullNameContainingIgnoreCaseMatchesPartialName() {
        millingBatchRepository.saveAndFlush(
                batch("MILL-2026-0001", farmer, procurement, MillingType.DIRECT_PROCUREMENT,
                        LocalDate.of(2026, 2, 10), true));
        millingBatchRepository.saveAndFlush(
                batch("MILL-2026-0002", otherFarmer, null, MillingType.CUSTOM_MILLING,
                        LocalDate.of(2026, 2, 10), true));

        List<MillingBatch> result = millingBatchRepository
                .findByFarmerFullNameContainingIgnoreCaseAndActiveTrue("ravi");

        assertEquals(1, result.size());
        assertEquals("Ravi Kumar", result.getFirst().getFarmer().getFullName());
    }

    @Test
    void sumInputPaddyWeightByProcurementTracksProcessedWeight() {
        millingBatchRepository.saveAndFlush(
                batch("MILL-2026-0001", farmer, procurement, MillingType.DIRECT_PROCUREMENT,
                        LocalDate.of(2026, 2, 10), true));
        millingBatchRepository.saveAndFlush(
                batch("MILL-2026-0002", farmer, procurement, MillingType.DIRECT_PROCUREMENT,
                        LocalDate.of(2026, 2, 11), false));

        assertAmount("1000.000",
                millingBatchRepository.sumInputPaddyWeightByProcurementId(procurement.getId()));
        assertAmount("0",
                millingBatchRepository.sumInputPaddyWeightByProcurementId(procurement.getId() + 999));
    }

    @Test
    void aggregatesInputOutputChargeAndPaymentsForFarmer() {
        millingBatchRepository.saveAndFlush(
                batch("MILL-2026-0001", farmer, procurement, MillingType.DIRECT_PROCUREMENT,
                        LocalDate.of(2026, 2, 10), true));
        millingBatchRepository.saveAndFlush(
                batch("MILL-2026-0002", farmer, null, MillingType.CUSTOM_MILLING,
                        LocalDate.of(2026, 2, 11), true));
        millingBatchRepository.saveAndFlush(
                batch("MILL-2026-0003", farmer, null, MillingType.CUSTOM_MILLING,
                        LocalDate.of(2026, 2, 12), false));

        assertAmount("2000.000", millingBatchRepository.sumInputPaddyWeightByFarmerId(farmer.getId()));
        assertAmount("1900.000", millingBatchRepository.sumTotalOutputWeightByFarmerId(farmer.getId()));
        assertAmount("4000.00", millingBatchRepository.sumTotalMillingChargeByFarmerId(farmer.getId()));
        assertAmount("1000.00", millingBatchRepository.sumPaidAmountByFarmerId(farmer.getId()));
        assertEquals(2L, millingBatchRepository.countByFarmerIdAndActiveTrue(farmer.getId()));
    }

    @Test
    void findTopByBatchCodeStartingWithReturnsHighestSequence() {
        millingBatchRepository.saveAndFlush(
                batch("MILL-2026-0001", farmer, procurement, MillingType.DIRECT_PROCUREMENT,
                        LocalDate.of(2026, 2, 10), true));
        millingBatchRepository.saveAndFlush(
                batch("MILL-2026-0002", farmer, null, MillingType.CUSTOM_MILLING,
                        LocalDate.of(2026, 2, 11), true));

        Optional<MillingBatch> latest = millingBatchRepository
                .findTopByBatchCodeStartingWithOrderByBatchCodeDesc("MILL-2026-");

        assertTrue(latest.isPresent());
        assertEquals("MILL-2026-0002", latest.get().getBatchCode());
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

    private Procurement procurement(String code, Farmer owner, BigDecimal netWeight) {
        Procurement entity = new Procurement();
        entity.setProcurementCode(code);
        entity.setFarmer(owner);
        entity.setProcurementDate(LocalDate.of(2026, 1, 15));
        entity.setPaddyVariety("BPT 5204");
        entity.setGrossWeight(netWeight);
        entity.setTareWeight(BigDecimal.ZERO);
        entity.setNetWeight(netWeight);
        entity.setPricePerKg(new BigDecimal("20.00"));
        entity.setTotalAmount(netWeight.multiply(new BigDecimal("20.00")));
        entity.setPaidAmount(BigDecimal.ZERO);
        entity.setBalanceAmount(entity.getTotalAmount());
        entity.setPaymentStatus(PaymentStatus.UNPAID);
        entity.setActive(true);
        return entity;
    }

    private MillingBatch batch(String code, Farmer owner, Procurement linkedProcurement,
                               MillingType type, LocalDate date, boolean active) {
        BigDecimal input = new BigDecimal("1000.000");
        MillingBatch batch = new MillingBatch();
        batch.setBatchCode(code);
        batch.setMillingType(type);
        batch.setFarmer(owner);
        batch.setProcurement(linkedProcurement);
        batch.setMillingDate(date);
        batch.setPaddyVariety("BPT 5204");
        batch.setInputPaddyWeight(input);
        batch.setHeadRiceWeight(new BigDecimal("600.000"));
        batch.setBrokenRiceWeight(new BigDecimal("150.000"));
        batch.setBranWeight(new BigDecimal("100.000"));
        batch.setHuskWeight(new BigDecimal("100.000"));
        batch.setTotalOutputWeight(new BigDecimal("950.000"));
        batch.setProcessingLossWeight(new BigDecimal("50.000"));
        batch.setMillingChargePerKg(new BigDecimal("2.00"));
        batch.setTotalMillingCharge(new BigDecimal("2000.00"));
        batch.setPaidAmount(new BigDecimal("500.00"));
        batch.setBalanceAmount(new BigDecimal("1500.00"));
        batch.setPaymentStatus(PaymentStatus.PARTIALLY_PAID);
        batch.setOwnershipType(type == MillingType.DIRECT_PROCUREMENT
                ? OwnershipType.MILL_OWNED : OwnershipType.FARMER_OWNED);
        batch.setActive(active);
        return batch;
    }

    private void assertAmount(String expected, BigDecimal actual) {
        assertEquals(0, new BigDecimal(expected).compareTo(actual),
                () -> "Expected " + expected + " but was " + actual);
    }
}
