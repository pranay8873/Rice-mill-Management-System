package com.ricemill.management.integration;

import com.ricemill.management.accounting.config.CoreAccountSeeder;
import com.ricemill.management.accounting.entity.Account;
import com.ricemill.management.accounting.entity.JournalEntry;
import com.ricemill.management.accounting.enums.AccountType;
import com.ricemill.management.accounting.enums.TransactionType;
import com.ricemill.management.accounting.repository.AccountRepository;
import com.ricemill.management.accounting.repository.JournalEntryRepository;
import com.ricemill.management.farmer.dto.request.FarmerRequestDTO;
import com.ricemill.management.farmer.dto.response.FarmerResponseDTO;
import com.ricemill.management.farmer.repository.FarmerRepository;
import com.ricemill.management.farmer.service.FarmerService;
import com.ricemill.management.procurement.dto.request.ProcurementRequestDTO;
import com.ricemill.management.procurement.dto.response.ProcurementResponseDTO;
import com.ricemill.management.procurement.enums.PaymentStatus;
import com.ricemill.management.procurement.repository.ProcurementRepository;
import com.ricemill.management.procurement.service.ProcurementService;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Regression test reproducing "Account not found: INV-001" on procurement creation
 * and verifying idempotent core account seeding, rollback atomicity, double-entry
 * journal postings (unpaid, partially paid, fully paid), and duplicate JE prevention.
 *
 * <p>Intentionally NOT annotated with @Transactional so rollback verification checks
 * real committed database state.</p>
 */
@SpringBootTest
@ActiveProfiles("test")
class ProcurementAccountProvisioningRegressionTest {

    @Autowired private ProcurementService procurementService;
    @Autowired private FarmerService farmerService;
    @Autowired private AccountRepository accountRepository;
    @Autowired private ProcurementRepository procurementRepository;
    @Autowired private JournalEntryRepository journalEntryRepository;
    @Autowired private FarmerRepository farmerRepository;

    @BeforeEach
    void clearBefore() {
        cleanAll();
    }

    @AfterEach
    void clearAfter() {
        cleanAll();
    }

    private void cleanAll() {
        journalEntryRepository.deleteAll();
        procurementRepository.deleteAll();
        farmerRepository.deleteAll();
        accountRepository.deleteAll();
    }

    private FarmerResponseDTO createFarmer() {
        String digits = String.valueOf(Math.abs(UUID.randomUUID().getLeastSignificantBits()));
        String phone = "9" + digits.substring(0, 9);
        return farmerService.registerFarmer(new FarmerRequestDTO(
                "Seeder Test Farmer", phone, null, "Village", "Mandal", "Nalgonda", "Telangana", "508001"));
    }

    @Test
    void missingInv001Account_failsAndRollsBackProcurementAndJournalEntries() {
        FarmerResponseDTO farmer = createFarmer();

        ProcurementRequestDTO req = new ProcurementRequestDTO(
                farmer.getId(), LocalDate.now(), "BPT-5204",
                new BigDecimal("100.000"), BigDecimal.ZERO,
                new BigDecimal("25.00"), BigDecimal.ZERO, null, "Should roll back");

        IllegalArgumentException ex = assertThrows(
                IllegalArgumentException.class,
                () -> procurementService.createProcurement(req));
        assertTrue(ex.getMessage().contains("INV-001"), "Expected missing INV-001 message, got: " + ex.getMessage());

        // Real committed DB state must have zero partial procurement or JE rows
        assertEquals(0L, procurementRepository.count());
        assertEquals(0L, journalEntryRepository.count());
    }

    @Test
    void coreAccountSeeder_isIdempotentAndPreservesExistingBalances() {
        // Pre-create INV-001 with a custom non-zero balance to prove seeder never overwrites it
        Account existingInv = new Account();
        existingInv.setAccountCode("INV-001");
        existingInv.setAccountName("Inventory");
        existingInv.setAccountType(AccountType.ASSET);
        existingInv.setOpeningBalance(new BigDecimal("1234.50"));
        existingInv.setCurrentBalance(new BigDecimal("1234.50"));
        existingInv.setIsActive(true);
        accountRepository.saveAndFlush(existingInv);

        // First run seeds only the 5 missing accounts (AP-001, CASH-001, AR-001, REV-001, ADV-001)
        int createdFirst = CoreAccountSeeder.seedMissingCoreAccounts(accountRepository);
        assertEquals(5, createdFirst);
        assertEquals(6L, accountRepository.count());

        // Second run is strictly a no-op with zero duplicates
        int createdSecond = CoreAccountSeeder.seedMissingCoreAccounts(accountRepository);
        assertEquals(0, createdSecond);
        assertEquals(6L, accountRepository.count());

        // Existing INV-001 balance was completely preserved
        Account reloadedInv = accountRepository.findByAccountCode("INV-001").orElseThrow();
        assertEquals(0, new BigDecimal("1234.50").compareTo(reloadedInv.getCurrentBalance()));
        assertEquals(0, new BigDecimal("1234.50").compareTo(reloadedInv.getOpeningBalance()));
        assertTrue(Boolean.TRUE.equals(reloadedInv.getIsActive()));
    }

    @Test
    void seededAccounts_unpaidPartialAndFullProcurements_postBalancedJEsAndBalances() {
        assertEquals(6, CoreAccountSeeder.seedMissingCoreAccounts(accountRepository));
        FarmerResponseDTO farmer = createFarmer();

        // 1. UNPAID: 100 kg * 25 = 2500.00 (paid 0, AP 2500)
        ProcurementResponseDTO unpaid = procurementService.createProcurement(new ProcurementRequestDTO(
                farmer.getId(), LocalDate.now(), "BPT-5204",
                new BigDecimal("100.000"), BigDecimal.ZERO,
                new BigDecimal("25.00"), BigDecimal.ZERO, null, "Unpaid lot"));
        assertEquals(PaymentStatus.UNPAID, unpaid.getPaymentStatus());

        // 2. PARTIALLY_PAID: 200 kg * 20 = 4000.00 (paid 1500, AP 2500)
        ProcurementResponseDTO partial = procurementService.createProcurement(new ProcurementRequestDTO(
                farmer.getId(), LocalDate.now(), "Sona Masoori",
                new BigDecimal("200.000"), BigDecimal.ZERO,
                new BigDecimal("20.00"), new BigDecimal("1500.00"), null, "Partial lot"));
        assertEquals(PaymentStatus.PARTIALLY_PAID, partial.getPaymentStatus());

        // 3. PAID: 100 kg * 30 = 3000.00 (paid 3000, AP 0)
        ProcurementResponseDTO paid = procurementService.createProcurement(new ProcurementRequestDTO(
                farmer.getId(), LocalDate.now(), "HMT",
                new BigDecimal("100.000"), BigDecimal.ZERO,
                new BigDecimal("30.00"), new BigDecimal("3000.00"), null, "Paid lot"));
        assertEquals(PaymentStatus.PAID, paid.getPaymentStatus());

        // Verify GL account balances: INV-001 = 9500.00, AP-001 = 5000.00, CASH-001 = -4500.00
        assertEquals(0, new BigDecimal("9500.00").compareTo(
                accountRepository.findByAccountCode("INV-001").orElseThrow().getCurrentBalance()));
        assertEquals(0, new BigDecimal("5000.00").compareTo(
                accountRepository.findByAccountCode("AP-001").orElseThrow().getCurrentBalance()));
        assertEquals(0, new BigDecimal("-4500.00").compareTo(
                accountRepository.findByAccountCode("CASH-001").orElseThrow().getCurrentBalance()));

        // Verify each procurement has exactly one active (unreversed) POSTED journal entry
        for (ProcurementResponseDTO p : List.of(unpaid, partial, paid)) {
            List<JournalEntry> activeJes = journalEntryRepository
                    .findByReferenceTypeAndReferenceId(TransactionType.ADJUSTMENT, p.getId()).stream()
                    .filter(je -> je.getStatus() == JournalEntry.Status.POSTED && !Boolean.TRUE.equals(je.getReversed()))
                    .toList();
            assertEquals(1, activeJes.size(), "Expected exactly 1 active JE for " + p.getProcurementCode());
        }

        // Updating the same procurement replaces its JE without creating duplicate active entries
        procurementService.updateProcurement(partial.getId(), new ProcurementRequestDTO(
                farmer.getId(), LocalDate.now(), "Sona Masoori",
                new BigDecimal("200.000"), BigDecimal.ZERO,
                new BigDecimal("20.00"), new BigDecimal("4000.00"), null, "Settled via update"));

        List<JournalEntry> partialActiveJes = journalEntryRepository
                .findByReferenceTypeAndReferenceId(TransactionType.ADJUSTMENT, partial.getId()).stream()
                .filter(je -> je.getStatus() == JournalEntry.Status.POSTED
                        && !Boolean.TRUE.equals(je.getReversed())
                        && je.getJournalNumber() != null
                        && !je.getJournalNumber().startsWith("REV-"))
                .toList();
        assertEquals(1, partialActiveJes.size(), "Expected exactly 1 active replacement JE after update");
        assertEquals(0, new BigDecimal("2500.00").compareTo(
                accountRepository.findByAccountCode("AP-001").orElseThrow().getCurrentBalance()));
        assertEquals(0, new BigDecimal("-7000.00").compareTo(
                accountRepository.findByAccountCode("CASH-001").orElseThrow().getCurrentBalance()));
    }

    @Test
    void inactiveInv001Account_rejectsAndRollsBackProcurement() {
        CoreAccountSeeder.seedMissingCoreAccounts(accountRepository);
        Account inv = accountRepository.findByAccountCode("INV-001").orElseThrow();
        inv.setIsActive(false);
        accountRepository.saveAndFlush(inv);

        FarmerResponseDTO farmer = createFarmer();
        ProcurementRequestDTO req = new ProcurementRequestDTO(
                farmer.getId(), LocalDate.now(), "BPT-5204",
                new BigDecimal("100.000"), BigDecimal.ZERO,
                new BigDecimal("25.00"), BigDecimal.ZERO, null, "Inactive account");

        IllegalArgumentException ex = assertThrows(
                IllegalArgumentException.class,
                () -> procurementService.createProcurement(req));
        assertTrue(ex.getMessage().contains("INV-001"));
        assertEquals(0L, procurementRepository.count());
        assertEquals(0L, journalEntryRepository.count());
    }
}
