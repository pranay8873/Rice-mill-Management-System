package com.ricemill.management.procurement.service.impl;

import com.ricemill.management.common.exception.ResourceNotFoundException;
import com.ricemill.management.farmer.entity.Farmer;
import com.ricemill.management.farmer.repository.FarmerRepository;
import com.ricemill.management.procurement.dto.request.ProcurementRequestDTO;
import com.ricemill.management.procurement.dto.response.FarmerProcurementSummaryDTO;
import com.ricemill.management.procurement.dto.response.ProcurementResponseDTO;
import com.ricemill.management.procurement.entity.Procurement;
import com.ricemill.management.procurement.enums.PaymentStatus;
import com.ricemill.management.procurement.mapper.ProcurementMapper;
import com.ricemill.management.procurement.repository.ProcurementRepository;
import com.ricemill.management.procurement.service.ProcurementService;
import com.ricemill.management.accounting.entity.Account;
import com.ricemill.management.accounting.entity.JournalEntry;
import com.ricemill.management.accounting.entity.JournalEntryLine;
import com.ricemill.management.accounting.enums.AccountType;
import com.ricemill.management.accounting.enums.TransactionType;
import com.ricemill.management.accounting.repository.AccountRepository;
import com.ricemill.management.accounting.repository.JournalEntryRepository;
import com.ricemill.management.accounting.service.JournalEntryService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Business rules for paddy procurement.
 *
 * <p>All derived values are calculated here, inside the transaction, so a persisted record is
 * always internally consistent: net weight, total amount, balance and payment status can never
 * disagree with the weights, rate and paid amount stored on the same row.</p>
 */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class ProcurementServiceImpl implements ProcurementService {

    private static final String PROCUREMENT_RESOURCE = "Procurement";
    private static final String FARMER_RESOURCE = "Farmer";
    private static final String CODE_PREFIX = "PROC";
    private static final int WEIGHT_SCALE = 3;
    private static final int AMOUNT_SCALE = 2;

    private final ProcurementRepository procurementRepository;
    private final FarmerRepository farmerRepository;
    private final ProcurementMapper procurementMapper;
    private final AccountRepository accountRepository;
    private final JournalEntryRepository journalEntryRepository;
    private final JournalEntryService journalEntryService;

    @Override
    @Transactional
    public ProcurementResponseDTO createProcurement(ProcurementRequestDTO request) {
        Farmer farmer = findActiveFarmer(request.getFarmerId());

        Procurement procurement = procurementMapper.toEntity(request);
        procurement.setFarmer(farmer);
        applyCalculations(procurement);
        procurement.setProcurementCode(generateProcurementCode(request.getProcurementDate().getYear()));

        procurement = procurementRepository.save(procurement);

        // Create accounting journal entry for the procurement
        Account inventoryAccount = findAccountByCode("INV-001");
        Account apAccount = findAccountByCode("AP-001");
        Account cashAccount = findAccountByCode("CASH-001");

        String journalNumber = "JE-PROC-" + procurement.getProcurementCode();
        JournalEntry entry = journalEntryService.createEntry(journalNumber,
                "Procurement: " + procurement.getProcurementCode(), TransactionType.ADJUSTMENT, procurement.getId());

        // Debit Inventory for total amount
        JournalEntryLine debitLine = new JournalEntryLine();
        debitLine.setDebitAmount(procurement.getTotalAmount());
        debitLine.setCreditAmount(java.math.BigDecimal.ZERO);
        debitLine.setAccount(inventoryAccount);
        entry.addLine(debitLine);

        // Credit AP for balance amount (if any)
        java.math.BigDecimal balance = procurement.getBalanceAmount();
        if (balance.compareTo(java.math.BigDecimal.ZERO) > 0) {
            JournalEntryLine apLine = new JournalEntryLine();
            apLine.setDebitAmount(java.math.BigDecimal.ZERO);
            apLine.setCreditAmount(balance);
            apLine.setAccount(apAccount);
            entry.addLine(apLine);
        }

        // Credit Cash for paid amount (if any)
        java.math.BigDecimal paid = procurement.getPaidAmount();
        if (paid.compareTo(java.math.BigDecimal.ZERO) > 0) {
            JournalEntryLine cashLine = new JournalEntryLine();
            cashLine.setDebitAmount(java.math.BigDecimal.ZERO);
            cashLine.setCreditAmount(paid);
            cashLine.setAccount(cashAccount);
            entry.addLine(cashLine);
        }

        journalEntryRepository.save(entry);
        journalEntryService.postEntry(entry.getId());

        return procurementMapper.toResponse(procurement);
    }

    @Override
    public ProcurementResponseDTO getProcurementById(Long id) {
        return procurementMapper.toResponse(findProcurementById(id));
    }

    @Override
    public List<ProcurementResponseDTO> getAllProcurements() {
        return procurementRepository.findByActiveTrue().stream()
                .map(procurementMapper::toResponse)
                .toList();
    }

    @Override
    @Transactional
    public ProcurementResponseDTO updateProcurement(Long id, ProcurementRequestDTO request) {
        Procurement procurement = findProcurementById(id);
        Farmer farmer = findActiveFarmer(request.getFarmerId());

        procurementMapper.updateEntity(request, procurement);
        procurement.setFarmer(farmer);

        // Recalculation keeps the derived columns in step with the new weights, rate and payment.
        applyCalculations(procurement);

        procurement = procurementRepository.saveAndFlush(procurement);

        // For posted procurements, create a reversal+replacement workflow
        // First, reverse any existing posted entries for this procurement
        Account inventoryAccount = findAccountByCode("INV-001");
        Account apAccount = findAccountByCode("AP-001");
        Account cashAccount = findAccountByCode("CASH-001");

        List<JournalEntry> existingEntries = journalEntryRepository.findByReferenceTypeAndReferenceId(TransactionType.ADJUSTMENT, procurement.getId());
        String baseJournalNumber = "JE-PROC-" + procurement.getProcurementCode();
        for (JournalEntry je : existingEntries) {
            if (isProcurementJournalEntry(je, baseJournalNumber)
                    && je.getStatus() == JournalEntry.Status.POSTED
                    && !Boolean.TRUE.equals(je.getReversed())) {
                journalEntryService.reverseEntry(je.getId());
            }
        }

        // Create new journal entry for the updated procurement with a unique short suffix (fits column length 30)
        Set<String> usedJournalNumbers = existingEntries.stream()
                .map(JournalEntry::getJournalNumber)
                .filter(Objects::nonNull)
                .collect(Collectors.toSet());
        int updateVersion = 1;
        String journalNumber = baseJournalNumber + "-U" + updateVersion;
        while (usedJournalNumbers.contains(journalNumber)) {
            updateVersion++;
            journalNumber = baseJournalNumber + "-U" + updateVersion;
        }
        JournalEntry entry = journalEntryService.createEntry(journalNumber,
                "Procurement update: " + procurement.getProcurementCode(), TransactionType.ADJUSTMENT, procurement.getId());

        JournalEntryLine debitLine = new JournalEntryLine();
        debitLine.setDebitAmount(procurement.getTotalAmount());
        debitLine.setCreditAmount(java.math.BigDecimal.ZERO);
        debitLine.setAccount(inventoryAccount);
        entry.addLine(debitLine);

        java.math.BigDecimal balance = procurement.getBalanceAmount();
        if (balance.compareTo(java.math.BigDecimal.ZERO) > 0) {
            JournalEntryLine apLine = new JournalEntryLine();
            apLine.setDebitAmount(java.math.BigDecimal.ZERO);
            apLine.setCreditAmount(balance);
            apLine.setAccount(apAccount);
            entry.addLine(apLine);
        }

        java.math.BigDecimal paid = procurement.getPaidAmount();
        if (paid.compareTo(java.math.BigDecimal.ZERO) > 0) {
            JournalEntryLine cashLine = new JournalEntryLine();
            cashLine.setDebitAmount(java.math.BigDecimal.ZERO);
            cashLine.setCreditAmount(paid);
            cashLine.setAccount(cashAccount);
            entry.addLine(cashLine);
        }

        journalEntryRepository.save(entry);
        journalEntryService.postEntry(entry.getId());

        return procurementMapper.toResponse(procurement);
    }

    @Override
    @Transactional
    public ProcurementResponseDTO deactivateProcurement(Long id) {
        Procurement procurement = findProcurementById(id);
        procurement.setActive(false);

        // Reverse accounting entries for deactivated procurement
        Account inventoryAccount = findAccountByCode("INV-001");
        Account apAccount = findAccountByCode("AP-001");

        List<JournalEntry> existingEntries = journalEntryRepository.findByReferenceTypeAndReferenceId(
                TransactionType.ADJUSTMENT, procurement.getId());
        String baseJournalNumber = "JE-PROC-" + procurement.getProcurementCode();
        for (JournalEntry je : existingEntries) {
            if (isProcurementJournalEntry(je, baseJournalNumber)
                    && je.getStatus() == JournalEntry.Status.POSTED
                    && !Boolean.TRUE.equals(je.getReversed())) {
                journalEntryService.reverseEntry(je.getId());
            }
        }

        return procurementMapper.toResponse(procurementRepository.saveAndFlush(procurement));
    }

    @Override
    public List<ProcurementResponseDTO> getProcurementsByFarmer(Long farmerId) {
        if (!farmerRepository.existsById(farmerId)) {
            throw ResourceNotFoundException.of(FARMER_RESOURCE, "id", farmerId);
        }

        return procurementRepository.findByFarmerIdAndActiveTrue(farmerId).stream()
                .map(procurementMapper::toResponse)
                .toList();
    }

    @Override
    public List<ProcurementResponseDTO> getProcurementsBetweenDates(LocalDate startDate, LocalDate endDate) {
        if (startDate == null || endDate == null) {
            throw new IllegalArgumentException("Both startDate and endDate are required");
        }
        if (startDate.isAfter(endDate)) {
            throw new IllegalArgumentException("startDate must not be after endDate");
        }

        return procurementRepository.findByProcurementDateBetweenAndActiveTrue(startDate, endDate).stream()
                .map(procurementMapper::toResponse)
                .toList();
    }

    @Override
    public List<ProcurementResponseDTO> searchByFarmerName(String farmerName) {
        if (farmerName == null || farmerName.isBlank()) {
            throw new IllegalArgumentException("Search farmer name must not be blank");
        }

        return procurementRepository
                .findByFarmerFullNameContainingIgnoreCaseAndActiveTrue(farmerName.trim()).stream()
                .map(procurementMapper::toResponse)
                .toList();
    }

    @Override
    public FarmerProcurementSummaryDTO getFarmerProcurementSummary(Long farmerId) {
        Farmer farmer = farmerRepository.findById(farmerId)
                .orElseThrow(() -> ResourceNotFoundException.of(FARMER_RESOURCE, "id", farmerId));

        BigDecimal totalAmount = defaultZero(procurementRepository.sumTotalAmountByFarmerId(farmerId));
        BigDecimal totalPaid = defaultZero(procurementRepository.sumPaidAmountByFarmerId(farmerId));

        return new FarmerProcurementSummaryDTO(
                farmer.getId(),
                farmer.getFullName(),
                procurementRepository.countByFarmerIdAndActiveTrue(farmerId),
                defaultZero(procurementRepository.sumNetWeightByFarmerId(farmerId)).setScale(WEIGHT_SCALE, RoundingMode.HALF_UP),
                totalAmount.setScale(AMOUNT_SCALE, RoundingMode.HALF_UP),
                totalPaid.setScale(AMOUNT_SCALE, RoundingMode.HALF_UP),
                totalAmount.subtract(totalPaid).setScale(AMOUNT_SCALE, RoundingMode.HALF_UP)
        );
    }

    /**
     * Validates every business rule and fills in the derived columns.
     *
     * <p>Bean Validation has already rejected missing or negatively valued input at the HTTP
     * boundary; these checks also protect direct service callers and enforce cross-field rules
     * that annotations cannot express.</p>
     */
    private void applyCalculations(Procurement procurement) {
        BigDecimal grossWeight = require(procurement.getGrossWeight(), "Gross weight");
        BigDecimal tareWeight = require(procurement.getTareWeight(), "Tare weight");
        BigDecimal pricePerKg = require(procurement.getPricePerKg(), "Price per kg");
        BigDecimal paidAmount = defaultZero(procurement.getPaidAmount());

        if (grossWeight.compareTo(BigDecimal.ZERO) <= 0) {
            throw new IllegalArgumentException("Gross weight must be greater than zero");
        }
        if (tareWeight.compareTo(BigDecimal.ZERO) < 0) {
            throw new IllegalArgumentException("Tare weight must be greater than or equal to zero");
        }
        if (tareWeight.compareTo(grossWeight) > 0) {
            throw new IllegalArgumentException("Tare weight cannot exceed gross weight");
        }
        if (pricePerKg.compareTo(BigDecimal.ZERO) <= 0) {
            throw new IllegalArgumentException("Price per kg must be greater than zero");
        }
        if (paidAmount.compareTo(BigDecimal.ZERO) < 0) {
            throw new IllegalArgumentException("Paid amount must be greater than or equal to zero");
        }

        BigDecimal netWeight = grossWeight.subtract(tareWeight).setScale(WEIGHT_SCALE, RoundingMode.HALF_UP);
        BigDecimal totalAmount = netWeight.multiply(pricePerKg).setScale(AMOUNT_SCALE, RoundingMode.HALF_UP);
        paidAmount = paidAmount.setScale(AMOUNT_SCALE, RoundingMode.HALF_UP);

        if (paidAmount.compareTo(totalAmount) > 0) {
            throw new IllegalArgumentException(
                    "Paid amount (%s) cannot exceed total amount (%s)".formatted(paidAmount, totalAmount));
        }

        procurement.setNetWeight(netWeight);
        procurement.setTotalAmount(totalAmount);
        procurement.setPaidAmount(paidAmount);
        procurement.setBalanceAmount(totalAmount.subtract(paidAmount).setScale(AMOUNT_SCALE, RoundingMode.HALF_UP));
        procurement.setPaymentStatus(resolvePaymentStatus(paidAmount, totalAmount));
    }

    private PaymentStatus resolvePaymentStatus(BigDecimal paidAmount, BigDecimal totalAmount) {
        if (paidAmount.compareTo(BigDecimal.ZERO) == 0) {
            return PaymentStatus.UNPAID;
        }
        if (paidAmount.compareTo(totalAmount) < 0) {
            return PaymentStatus.PARTIALLY_PAID;
        }
        return PaymentStatus.PAID;
    }

    private Procurement findProcurementById(Long id) {
        return procurementRepository.findByIdAndActiveTrue(id)
                .orElseThrow(() -> ResourceNotFoundException.of(PROCUREMENT_RESOURCE, "id", id));
    }

    private Farmer findActiveFarmer(Long farmerId) {
        if (farmerId == null) {
            throw new IllegalArgumentException("Farmer id is required");
        }

        Farmer farmer = farmerRepository.findById(farmerId)
                .orElseThrow(() -> ResourceNotFoundException.of(FARMER_RESOURCE, "id", farmerId));

        if (!Boolean.TRUE.equals(farmer.getActive())) {
            throw new ResourceNotFoundException(
                    "Farmer with id '%s' is inactive and cannot be used for procurement".formatted(farmerId));
        }
        return farmer;
    }

    /**
     * Produces the next sequential code for the procurement year, e.g. {@code PROC-2026-0003}.
     * Soft-deleted rows keep their codes, so the maximum existing suffix is used rather than a
     * count; the unique database constraint remains the final guarantee.
     */
    private String generateProcurementCode(int year) {
        String prefix = "%s-%d-".formatted(CODE_PREFIX, year);

        long sequence = procurementRepository
                .findTopByProcurementCodeStartingWithOrderByProcurementCodeDesc(prefix)
                .map(procurement -> parseSequence(procurement.getProcurementCode(), prefix) + 1)
                .orElse(1L);

        String candidate = "%s%04d".formatted(prefix, sequence);
        while (procurementRepository.findByProcurementCode(candidate).isPresent()) {
            sequence++;
            candidate = "%s%04d".formatted(prefix, sequence);
        }
        return candidate;
    }

    private long parseSequence(String procurementCode, String prefix) {
        try {
            return Long.parseLong(procurementCode.substring(prefix.length()));
        } catch (NumberFormatException ex) {
            return 0L;
        }
    }

    private BigDecimal require(BigDecimal value, String fieldName) {
        if (value == null) {
            throw new IllegalArgumentException(fieldName + " is required");
        }
        return value;
    }

    private BigDecimal defaultZero(BigDecimal value) {
        return value == null ? BigDecimal.ZERO : value;
    }

    private boolean isProcurementJournalEntry(JournalEntry je, String baseJournalNumber) {
        String jn = je.getJournalNumber();
        return jn != null && (jn.equals(baseJournalNumber) || jn.startsWith(baseJournalNumber + "-U"));
    }

    private Account findAccountByCode(String accountCode) {
        return accountRepository.findByAccountCode(accountCode)
                .orElseThrow(() -> new IllegalArgumentException("Account not found: " + accountCode));
    }
}
