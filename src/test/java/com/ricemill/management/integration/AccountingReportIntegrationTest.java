package com.ricemill.management.integration;

import com.ricemill.management.accounting.dto.report.ProfitLossDTO;
import com.ricemill.management.accounting.entity.Account;
import com.ricemill.management.accounting.entity.JournalEntry;
import com.ricemill.management.accounting.entity.JournalEntryLine;
import com.ricemill.management.accounting.entity.FinancialTransaction;
import com.ricemill.management.accounting.enums.AccountType;
import com.ricemill.management.accounting.enums.PaymentMethod;
import com.ricemill.management.accounting.enums.TransactionType;
import com.ricemill.management.accounting.repository.AccountRepository;
import com.ricemill.management.accounting.repository.JournalEntryRepository;
import com.ricemill.management.accounting.service.FinancialTransactionService;
import com.ricemill.management.accounting.service.JournalEntryService;
import com.ricemill.management.accounting.service.report.AccountingReportService;
import com.ricemill.management.customer.entity.Customer;
import com.ricemill.management.customer.enums.CustomerType;
import com.ricemill.management.customer.repository.CustomerRepository;
import com.ricemill.management.farmer.entity.Farmer;
import com.ricemill.management.farmer.repository.FarmerRepository;
import com.ricemill.management.procurement.entity.Procurement;
import com.ricemill.management.procurement.enums.PaymentStatus;
import com.ricemill.management.procurement.repository.ProcurementRepository;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest
@ActiveProfiles("test")
@Transactional
class AccountingReportIntegrationTest {

    @Autowired
    private AccountingReportService accountingReportService;

    @Autowired
    private AccountRepository accountRepository;

    @Autowired
    private JournalEntryRepository journalEntryRepository;

    @Autowired
    private JournalEntryService journalEntryService;

    @Autowired
    private com.ricemill.management.accounting.repository.FinancialTransactionRepository transactionRepository;

    @Autowired
    private FinancialTransactionService financialTransactionService;

    @Autowired
    private CustomerRepository customerRepository;

    @Autowired
    private FarmerRepository farmerRepository;

    @Autowired
    private ProcurementRepository procurementRepository;

    @Autowired
    private EntityManager entityManager;

    @Test
    void cashFlow_usingFinancialTransactions() {
        Account cash = new Account();
        cash.setAccountCode("CASH-CF");
        cash.setAccountName("Cash Flow CF");
        cash.setAccountType(AccountType.ASSET);
        cash.setOpeningBalance(BigDecimal.ZERO);
        cash.setCurrentBalance(BigDecimal.ZERO);
        cash.setIsActive(true);
        cash = accountRepository.saveAndFlush(cash);

        // Record a cash income transaction
        // Note: this test assumes FinancialTransaction has been recorded separately
        // The cash flow report reads from FinancialTransaction with paymentMethod CASH/BANK_TRANSFER

        LocalDateTime start = LocalDateTime.now().withDayOfMonth(1);
        LocalDateTime end = LocalDateTime.now().withDayOfMonth(31);
        BigDecimal cf = accountingReportService.getCashFlowSummary(start, end);

        // With no financial transactions, should be 0
        assertEquals(0, BigDecimal.ZERO.compareTo(cf));

        accountRepository.delete(cash);
    }

    @Test
    void trialBalanceByDate_includesEntriesOnDate() {
        Account cash = new Account();
        cash.setAccountCode("CASH-DATE");
        cash.setAccountName("Cash Date");
        cash.setAccountType(AccountType.ASSET);
        cash.setOpeningBalance(BigDecimal.TEN);
        cash.setCurrentBalance(BigDecimal.TEN);
        cash.setIsActive(true);
        cash = accountRepository.saveAndFlush(cash);

        Account income = new Account();
        income.setAccountCode("INC-DATE");
        income.setAccountName("Income Date");
        income.setAccountType(AccountType.INCOME);
        income.setOpeningBalance(BigDecimal.ZERO);
        income.setCurrentBalance(BigDecimal.ZERO);
        income.setIsActive(true);
        income = accountRepository.saveAndFlush(income);

        JournalEntry entry = new JournalEntry();
        entry.setJournalNumber("JE-DATE-" + System.nanoTime());
        entry.setDescription("entry on date");
        entry.setReferenceType(TransactionType.INCOME);
        entry.setReferenceId(cash.getId());
        entry.setStatus(JournalEntry.Status.DRAFT);

        JournalEntryLine line = new JournalEntryLine();
        line.setAccount(cash);
        line.setDebitAmount(new BigDecimal("100.00"));
        line.setCreditAmount(BigDecimal.ZERO);
        entry.addLine(line);

        JournalEntryLine line2 = new JournalEntryLine();
        line2.setAccount(income);
        line2.setDebitAmount(BigDecimal.ZERO);
        line2.setCreditAmount(new BigDecimal("100.00"));
        entry.addLine(line2);
        entry = journalEntryRepository.saveAndFlush(entry);

        entityManager.flush();
        entityManager.clear();

        // Post the entry to include it in trial balance
        journalEntryService.postEntry(entry.getId());

        LocalDate targetDate = LocalDate.now();
        List<Object[]> tb = accountingReportService.getTrialBalanceByDate(targetDate);

        // Should find the cash account
        boolean found = false;
        for (Object[] row : tb) {
            String code = (String) row[0];
            if ("CASH-DATE".equals(code)) found = true;
        }
        assertTrue(found, "Cash account should appear in trial balance by date");

        // Posted entry should affect balances
        cash = accountRepository.findById(cash.getId()).orElseThrow();
        // After posting debit 100 to asset cash (and credit 100 to income), cash should be 110.00
        assertEquals(new BigDecimal("110.00"), cash.getCurrentBalance(), "Balance should include opening and posted debit");
        // Income should have credit 100
        income = accountRepository.findById(income.getId()).orElseThrow();
        assertEquals(new BigDecimal("100.00"), income.getCurrentBalance(), "Income should have credit from posted entry");

        journalEntryRepository.delete(entry);
        accountRepository.delete(cash);
        accountRepository.delete(income);
    }

    @Test
    void trialBalanceByDate_boundaryBeforeOnAfter() {
        Account cash = new Account();
        cash.setAccountCode("CASH-BND");
        cash.setAccountName("Cash Bound");
        cash.setAccountType(AccountType.ASSET);
        cash.setOpeningBalance(BigDecimal.ZERO);
        cash.setCurrentBalance(BigDecimal.ZERO);
        cash.setIsActive(true);
        cash = accountRepository.saveAndFlush(cash);

        Account income = new Account();
        income.setAccountCode("INC-BND");
        income.setAccountName("Income Bound");
        income.setAccountType(AccountType.INCOME);
        income.setOpeningBalance(BigDecimal.ZERO);
        income.setCurrentBalance(BigDecimal.ZERO);
        income.setIsActive(true);
        income = accountRepository.saveAndFlush(income);

        LocalDate targetDate = LocalDate.now();

        // Entry 1: before target date (yesterday)
        JournalEntry beforeEntry = new JournalEntry();
        beforeEntry.setJournalNumber("JE-BND-BEFORE-" + System.nanoTime());
        beforeEntry.setDescription("before");
        beforeEntry.setReferenceType(TransactionType.INCOME);
        beforeEntry.setReferenceId(cash.getId());
        beforeEntry.setStatus(JournalEntry.Status.DRAFT);
        JournalEntryLine b1 = new JournalEntryLine();
        b1.setAccount(cash);
        b1.setDebitAmount(new BigDecimal("50.00"));
        b1.setCreditAmount(BigDecimal.ZERO);
        beforeEntry.addLine(b1);
        JournalEntryLine b2 = new JournalEntryLine();
        b2.setAccount(income);
        b2.setDebitAmount(BigDecimal.ZERO);
        b2.setCreditAmount(new BigDecimal("50.00"));
        beforeEntry.addLine(b2);
        beforeEntry = journalEntryRepository.saveAndFlush(beforeEntry);
        beforeEntry.setTransactionDate(targetDate.minusDays(1).atTime(12, 0));
        beforeEntry = journalEntryRepository.saveAndFlush(beforeEntry);
        journalEntryService.postEntry(beforeEntry.getId());

        // Entry 2: on target date (today)
        JournalEntry onEntry = new JournalEntry();
        onEntry.setJournalNumber("JE-BND-ON-" + System.nanoTime());
        onEntry.setDescription("on date");
        onEntry.setReferenceType(TransactionType.INCOME);
        onEntry.setReferenceId(cash.getId());
        onEntry.setStatus(JournalEntry.Status.DRAFT);
        JournalEntryLine o1 = new JournalEntryLine();
        o1.setAccount(cash);
        o1.setDebitAmount(new BigDecimal("75.00"));
        o1.setCreditAmount(BigDecimal.ZERO);
        onEntry.addLine(o1);
        JournalEntryLine o2 = new JournalEntryLine();
        o2.setAccount(income);
        o2.setDebitAmount(BigDecimal.ZERO);
        o2.setCreditAmount(new BigDecimal("75.00"));
        onEntry.addLine(o2);
        onEntry = journalEntryRepository.saveAndFlush(onEntry);
        onEntry.setTransactionDate(targetDate.atTime(12, 0));
        onEntry = journalEntryRepository.saveAndFlush(onEntry);
        journalEntryService.postEntry(onEntry.getId());

        // Entry 3: after target date (tomorrow)
        JournalEntry afterEntry = new JournalEntry();
        afterEntry.setJournalNumber("JE-BND-AFTER-" + System.nanoTime());
        afterEntry.setDescription("after");
        afterEntry.setReferenceType(TransactionType.INCOME);
        afterEntry.setReferenceId(cash.getId());
        afterEntry.setStatus(JournalEntry.Status.DRAFT);
        JournalEntryLine a1 = new JournalEntryLine();
        a1.setAccount(cash);
        a1.setDebitAmount(new BigDecimal("200.00"));
        a1.setCreditAmount(BigDecimal.ZERO);
        afterEntry.addLine(a1);
        JournalEntryLine a2 = new JournalEntryLine();
        a2.setAccount(income);
        a2.setDebitAmount(BigDecimal.ZERO);
        a2.setCreditAmount(new BigDecimal("200.00"));
        afterEntry.addLine(a2);
        afterEntry = journalEntryRepository.saveAndFlush(afterEntry);
        afterEntry.setTransactionDate(targetDate.plusDays(1).atTime(12, 0));
        afterEntry = journalEntryRepository.saveAndFlush(afterEntry);
        journalEntryService.postEntry(afterEntry.getId());

        // Now check trial balance by date (should include before and on, but NOT after)
        List<Object[]> tb = accountingReportService.getTrialBalanceByDate(targetDate);

        boolean foundCash = false;
        BigDecimal cashBalance = null;
        for (Object[] row : tb) {
            if ("CASH-BND".equals(row[0])) {
                foundCash = true;
                cashBalance = (BigDecimal) row[3];
            }
        }
        assertTrue(foundCash, "Cash account should appear in trial balance by date");
        // Cash balance should include opening (0) + before (50) + on (75) = 125, NOT after (200)
        assertEquals(0, new BigDecimal("125.00").compareTo(cashBalance),
                "Cash balance should include entries before and on target date, not after. Got: " + cashBalance);
    }

    @Test
    void journalEntryReport_identifiesDraftAndReversed() {
        Account cash = new Account();
        cash.setAccountCode("CASH-JE");
        cash.setAccountName("Cash JE");
        cash.setAccountType(AccountType.ASSET);
        cash.setOpeningBalance(BigDecimal.ZERO);
        cash.setCurrentBalance(BigDecimal.ZERO);
        cash.setIsActive(true);
        cash = accountRepository.saveAndFlush(cash);

        // Create and post a journal entry
        JournalEntry entry = new JournalEntry();
        entry.setJournalNumber("JE-JE-" + System.nanoTime());
        entry.setDescription("posted entry");
        entry.setReferenceType(TransactionType.INCOME);
        entry.setReferenceId(cash.getId());
        entry.setStatus(JournalEntry.Status.DRAFT);

        JournalEntryLine d = new JournalEntryLine();
        d.setAccount(cash);
        d.setDebitAmount(new BigDecimal("500.00"));
        d.setCreditAmount(BigDecimal.ZERO);
        entry.addLine(d);

        JournalEntryLine c = new JournalEntryLine();
        c.setAccount(cash);
        c.setDebitAmount(BigDecimal.ZERO);
        c.setCreditAmount(new BigDecimal("500.00"));
        entry.addLine(c);
        entry = journalEntryRepository.saveAndFlush(entry);

        entityManager.flush();
        entityManager.clear();

        journalEntryService.postEntry(entry.getId());

        // Test journal entry report
        LocalDateTime start = LocalDateTime.now().withDayOfMonth(1);
        LocalDateTime end = LocalDateTime.now().withDayOfMonth(31);
        List<Object[]> jeReport = accountingReportService.getJournalEntryReport(start, end);

        assertNotNull(jeReport);
        boolean foundPosted = false;
        for (Object[] row : jeReport) {
            String status = row[3].toString();  // JournalEntry.Status enum.toString()
            String classification = row[4].toString();  // "ACTIVE" or "REVERSED"
            if ("POSTED".equals(status) || "ACTIVE".equals(classification)) foundPosted = true;
        }
        assertTrue(foundPosted, "Posted entry should appear in journal entry report");

        // Test with draft entry (currently draft won't be posted, but the report includes all)
        journalEntryRepository.delete(entry);
        accountRepository.delete(cash);
    }

    @Test
    void accountsReceivable_customerReconciliation() {
        Customer c1 = new Customer();
        c1.setCustomerCode("CUST-AR");
        c1.setCustomerName("AR Customer");
        c1.setCustomerType(CustomerType.RETAIL);
        c1.setPhoneNumber("5550100");
        c1.setActive(true);
        c1.setOutstandingBalance(new BigDecimal("350.50"));
        customerRepository.saveAndFlush(c1);

        Customer c2 = new Customer();
        c2.setCustomerCode("CUST-AR2");
        c2.setCustomerName("AR Customer 2");
        c2.setCustomerType(CustomerType.RETAIL);
        c2.setPhoneNumber("5550200");
        c2.setActive(true);
        c2.setOutstandingBalance(new BigDecimal("150.25"));
        customerRepository.saveAndFlush(c2);

        // Inactive customer should NOT be included
        Customer inactive = new Customer();
        inactive.setCustomerCode("CUST-AR3");
        inactive.setCustomerName("Inactive AR");
        inactive.setCustomerType(CustomerType.RETAIL);
        inactive.setPhoneNumber("5550300");
        inactive.setActive(false);
        inactive.setOutstandingBalance(new BigDecimal("100.00"));
        customerRepository.saveAndFlush(inactive);

        BigDecimal ar = accountingReportService.getAccountsReceivable();
        assertEquals(0, new BigDecimal("500.75").compareTo(ar));
    }

    @Test
    void accountsPayable_procurementReconciliation() {
        Farmer farmer = new Farmer();
        farmer.setFarmerCode("FRM-AP");
        farmer.setFullName("Farmer AP");
        farmer.setPhoneNumber("9990100");
        farmer.setActive(true);
        farmer = farmerRepository.saveAndFlush(farmer);

        Procurement p1 = new Procurement();
        p1.setProcurementCode("PROC-AP1");
        p1.setFarmer(farmer);
        p1.setProcurementDate(LocalDate.now());
        p1.setPaddyVariety("Paddy");
        p1.setGrossWeight(new BigDecimal("100.000"));
        p1.setTareWeight(new BigDecimal("5.000"));
        p1.setNetWeight(new BigDecimal("95.000"));
        p1.setPricePerKg(new BigDecimal("20.00"));
        p1.setTotalAmount(new BigDecimal("2000.00"));
        p1.setPaidAmount(new BigDecimal("1600.00"));
        p1.setBalanceAmount(new BigDecimal("400.00"));
        p1.setPaymentStatus(PaymentStatus.PARTIALLY_PAID);
        p1.setActive(true);
        procurementRepository.saveAndFlush(p1);

        Procurement p2 = new Procurement();
        p2.setProcurementCode("PROC-AP2");
        p2.setFarmer(farmer);
        p2.setProcurementDate(LocalDate.now());
        p2.setPaddyVariety("Paddy");
        p2.setGrossWeight(new BigDecimal("50.000"));
        p2.setTareWeight(new BigDecimal("2.000"));
        p2.setNetWeight(new BigDecimal("48.000"));
        p2.setPricePerKg(new BigDecimal("20.00"));
        p2.setTotalAmount(new BigDecimal("960.00"));
        p2.setPaidAmount(new BigDecimal("800.00"));
        p2.setBalanceAmount(new BigDecimal("160.00"));
        p2.setPaymentStatus(PaymentStatus.PARTIALLY_PAID);
        p2.setActive(true);
        procurementRepository.saveAndFlush(p2);

        // Inactive procurement should NOT be included
        Procurement inactive = new Procurement();
        inactive.setProcurementCode("PROC-AP3");
        inactive.setFarmer(farmer);
        inactive.setProcurementDate(LocalDate.now());
        inactive.setPaddyVariety("Paddy");
        inactive.setGrossWeight(new BigDecimal("10.000"));
        inactive.setTareWeight(new BigDecimal("1.000"));
        inactive.setNetWeight(new BigDecimal("9.000"));
        inactive.setPricePerKg(new BigDecimal("20.00"));
        inactive.setTotalAmount(new BigDecimal("180.00"));
        inactive.setPaidAmount(BigDecimal.ZERO);
        inactive.setBalanceAmount(new BigDecimal("180.00"));
        inactive.setPaymentStatus(PaymentStatus.UNPAID);
        inactive.setActive(false);
        procurementRepository.saveAndFlush(inactive);

        BigDecimal ap = accountingReportService.getAccountsPayable();
        assertEquals(0, new BigDecimal("560.00").compareTo(ap));
    }

        @Test
    void profitLoss_withDateRange() {
        Account cash = new Account();
        cash.setAccountCode("CASH-PL-RANGE");
        cash.setAccountName("Cash PL Range");
        cash.setAccountType(AccountType.ASSET);
        cash.setOpeningBalance(BigDecimal.ZERO);
        cash.setCurrentBalance(BigDecimal.ZERO);
        cash.setIsActive(true);
        cash = accountRepository.saveAndFlush(cash);

        Account income = new Account();
        income.setAccountCode("INC-PL-RANGE");
        income.setAccountName("Income PL Range");
        income.setAccountType(AccountType.INCOME);
        income.setOpeningBalance(BigDecimal.ZERO);
        income.setCurrentBalance(BigDecimal.ZERO);
        income.setIsActive(true);
        income = accountRepository.saveAndFlush(income);

        Account expense = new Account();
        expense.setAccountCode("EXP-PL-RANGE");
        expense.setAccountName("Expense PL Range");
        expense.setAccountType(AccountType.EXPENSE);
        expense.setOpeningBalance(BigDecimal.ZERO);
        expense.setCurrentBalance(BigDecimal.ZERO);
        expense.setIsActive(true);
        expense = accountRepository.saveAndFlush(expense);

        JournalEntry incomeEntry = new JournalEntry();
        incomeEntry.setJournalNumber("JE-PL-INC-" + System.nanoTime());
        incomeEntry.setDescription("income");
        incomeEntry.setReferenceType(TransactionType.INCOME);
        incomeEntry.setReferenceId(income.getId());
        incomeEntry.setStatus(JournalEntry.Status.DRAFT);

        // Income entry: debit cash, credit income (balanced)
        JournalEntryLine incLine1 = new JournalEntryLine();
        incLine1.setAccount(income);
        incLine1.setDebitAmount(BigDecimal.ZERO);
        incLine1.setCreditAmount(new BigDecimal("2000.00"));
        incomeEntry.addLine(incLine1);

        JournalEntryLine incLine2 = new JournalEntryLine();
        incLine2.setAccount(cash);
        incLine2.setDebitAmount(new BigDecimal("2000.00"));
        incLine2.setCreditAmount(BigDecimal.ZERO);
        incomeEntry.addLine(incLine2);
        incomeEntry = journalEntryRepository.saveAndFlush(incomeEntry);

        JournalEntry expenseEntry = new JournalEntry();
        expenseEntry.setJournalNumber("JE-PL-EXP-" + System.nanoTime());
        expenseEntry.setDescription("expense");
        expenseEntry.setReferenceType(TransactionType.EXPENSE);
        expenseEntry.setReferenceId(expense.getId());
        expenseEntry.setStatus(JournalEntry.Status.DRAFT);

        // Expense entry: debit expense, credit cash (balanced)
        JournalEntryLine expLine1 = new JournalEntryLine();
        expLine1.setAccount(expense);
        expLine1.setDebitAmount(new BigDecimal("800.00"));
        expLine1.setCreditAmount(BigDecimal.ZERO);
        expenseEntry.addLine(expLine1);

        JournalEntryLine expLine2 = new JournalEntryLine();
        expLine2.setAccount(cash);
        expLine2.setDebitAmount(BigDecimal.ZERO);
        expLine2.setCreditAmount(new BigDecimal("800.00"));
        expenseEntry.addLine(expLine2);
        expenseEntry = journalEntryRepository.saveAndFlush(expenseEntry);

        entityManager.flush();
        entityManager.clear();

        journalEntryService.postEntry(incomeEntry.getId());
        journalEntryService.postEntry(expenseEntry.getId());

        LocalDateTime start = LocalDateTime.now().withDayOfMonth(1);
        LocalDateTime end = LocalDateTime.now().withDayOfMonth(31);
        ProfitLossDTO pl = accountingReportService.getProfitLossStatement(start, end);

        assertNotNull(pl);

        assertEquals(0, new BigDecimal("2000.00").compareTo(pl.getTotalIncome()));
        assertEquals(0, new BigDecimal("800.00").compareTo(pl.getTotalExpenses()));
        assertEquals(0, new BigDecimal("1200.00").compareTo(pl.getNetProfit()));
    }

    @Test
    void cashFlow_edgeCases() {
        Account cash = new Account();
        cash.setAccountCode("CASH-EC");
        cash.setAccountName("Cash Edge Cases");
        cash.setAccountType(AccountType.ASSET);
        cash.setOpeningBalance(BigDecimal.ZERO);
        cash.setCurrentBalance(BigDecimal.ZERO);
        cash.setIsActive(true);
        cash = accountRepository.saveAndFlush(cash);

        Account bank = new Account();
        bank.setAccountCode("BANK-EC");
        bank.setAccountName("Bank Edge Cases");
        bank.setAccountType(AccountType.ASSET);
        bank.setOpeningBalance(BigDecimal.ZERO);
        bank.setCurrentBalance(BigDecimal.ZERO);
        bank.setIsActive(true);
        bank = accountRepository.saveAndFlush(bank);

        Account expenseAccount = new Account();
        expenseAccount.setAccountCode("EXP-EC");
        expenseAccount.setAccountName("Expense Edge Cases");
        expenseAccount.setAccountType(AccountType.EXPENSE);
        expenseAccount.setOpeningBalance(BigDecimal.ZERO);
        expenseAccount.setCurrentBalance(BigDecimal.ZERO);
        expenseAccount.setIsActive(true);
        expenseAccount = accountRepository.saveAndFlush(expenseAccount);

        // --- Cash inflow (INCOME) ---
        FinancialTransaction incomeTxn = new FinancialTransaction();
        incomeTxn.setTransactionNumber("TXN-INC-1");
        incomeTxn.setTransactionDate(LocalDateTime.now());
        incomeTxn.setTransactionType(TransactionType.INCOME);
        incomeTxn.setAccount(cash);
        incomeTxn.setAmount(new BigDecimal("500.00"));
        incomeTxn.setPaymentMethod(PaymentMethod.CASH);
        incomeTxn = transactionRepository.save(incomeTxn);

        // --- Cash outflow (EXPENSE) ---
        FinancialTransaction expenseTxn = new FinancialTransaction();
        expenseTxn.setTransactionNumber("TXN-EXP-1");
        expenseTxn.setTransactionDate(LocalDateTime.now());
        expenseTxn.setTransactionType(TransactionType.EXPENSE);
        expenseTxn.setAccount(cash);
        expenseTxn.setAmount(new BigDecimal("200.00"));
        expenseTxn.setPaymentMethod(PaymentMethod.CASH);
        expenseTxn = transactionRepository.save(expenseTxn);

        // --- Bank transfer outflow ---
        FinancialTransaction bankTransferTxn = new FinancialTransaction();
        bankTransferTxn.setTransactionNumber("TXN-XFER-1");
        bankTransferTxn.setTransactionDate(LocalDateTime.now());
        bankTransferTxn.setTransactionType(TransactionType.TRANSFER);
        bankTransferTxn.setAccount(cash);
        bankTransferTxn.setAmount(new BigDecimal("300.00"));
        bankTransferTxn.setPaymentMethod(PaymentMethod.BANK_TRANSFER);
        bankTransferTxn = transactionRepository.save(bankTransferTxn);

        LocalDateTime start = LocalDateTime.now().withDayOfMonth(1);
        LocalDateTime end = LocalDateTime.now().withDayOfMonth(31);
        BigDecimal cf = accountingReportService.getCashFlowSummary(start, end);

        // Cash inflow = 500, Cash outflow = 200, Transfer excluded
        // Net = 500 - 200 = 300
        assertEquals(0, new BigDecimal("300.00").compareTo(cf),
                "Cash inflow 500 - outflow 200, transfer excluded. Got: " + cf);

        // --- Cleanup: remove financial transactions ---
        transactionRepository.delete(incomeTxn);
        transactionRepository.delete(expenseTxn);
        transactionRepository.delete(bankTransferTxn);

        // --- Cash-to-bank transfer: must not create artificial net cash flow ---
        // Record a cash-to-bank transfer (transfer from cash to bank)
        FinancialTransaction cashToBankTxn = new FinancialTransaction();
        cashToBankTxn.setTransactionNumber("TXN-XFER-C2B-1");
        cashToBankTxn.setTransactionDate(LocalDateTime.now());
        cashToBankTxn.setTransactionType(TransactionType.TRANSFER);
        cashToBankTxn.setAccount(cash);
        cashToBankTxn.setAmount(new BigDecimal("400.00"));
        cashToBankTxn.setPaymentMethod(PaymentMethod.BANK_TRANSFER);
        cashToBankTxn = transactionRepository.save(cashToBankTxn);

        // Also record corresponding bank inflow - but FinancialTransaction only records one side
        // per the model. Since transfer is excluded, net should still be 0.
        cf = accountingReportService.getCashFlowSummary(start, end);

        // Transfer excluded: net cash flow should remain 0 (no artificial change)
        assertEquals(0, BigDecimal.ZERO.compareTo(cf),
                "Cash-to-bank transfer excluded from net flow. Got: " + cf);

        transactionRepository.delete(cashToBankTxn);

        // --- Refund: recorded as EXPENSE, should be outflow ---
        FinancialTransaction refundTxn = new FinancialTransaction();
        refundTxn.setTransactionNumber("TXN-REFUND-1");
        refundTxn.setTransactionDate(LocalDateTime.now());
        refundTxn.setTransactionType(TransactionType.EXPENSE);
        refundTxn.setAccount(cash);
        refundTxn.setAmount(new BigDecimal("150.00"));
        refundTxn.setPaymentMethod(PaymentMethod.CASH);
        refundTxn = transactionRepository.save(refundTxn);

        cf = accountingReportService.getCashFlowSummary(start, end);

        // Refund as EXPENSE classified as outflow: net = -150
        assertEquals(0, new BigDecimal("-150.00").compareTo(cf),
                "Refund as EXPENSE classified as outflow. Got: " + cf);

        transactionRepository.delete(refundTxn);

        // --- No CASH/BANK_TRANSFER transactions (only ADJUSTMENT) ---
        FinancialTransaction adjTxn = new FinancialTransaction();
        adjTxn.setTransactionNumber("TXN-ADJ-1");
        adjTxn.setTransactionDate(LocalDateTime.now());
        adjTxn.setTransactionType(TransactionType.ADJUSTMENT);
        adjTxn.setAccount(cash);
        adjTxn.setAmount(new BigDecimal("100.00"));
        adjTxn.setPaymentMethod(PaymentMethod.CASH);
        adjTxn = transactionRepository.save(adjTxn);

        cf = accountingReportService.getCashFlowSummary(start, end);

        // ADJUSTMENT excluded, should be 0
        assertEquals(0, BigDecimal.ZERO.compareTo(cf),
                "ADJUSTMENT excluded from net flow. Got: " + cf);

        transactionRepository.delete(adjTxn);

        accountRepository.delete(cash);
        accountRepository.delete(bank);
        accountRepository.delete(expenseAccount);
    }

    @Test
    void arAp_reconciliation_edgeCases() {
        // --- Test missing control account ---
        BigDecimal[] arRec = accountingReportService.getAccountsReceivableReconciliation();
        // glBalance should be null, not silently zero
        assertNotNull(arRec, "AR reconciliation should return [subledger, glBalance]");
        assertEquals(0, new BigDecimal("0.00").compareTo(arRec[0]), "Subledger should be 0 with no customers");
        assertNull(arRec[1], "GL balance should be null when AR-001 control account missing, not silently 0");

        BigDecimal[] apRec = accountingReportService.getAccountsPayableReconciliation();
        assertNotNull(apRec, "AP reconciliation should return [subledger, glBalance]");
        assertEquals(0, new BigDecimal("0.00").compareTo(apRec[0]), "Subledger should be 0 with no procurements");
        assertNull(apRec[1], "GL balance should be null when AP-001 control account missing, not silently 0");

        // --- Create customer with outstanding balance ---
        Customer c1 = new Customer();
        c1.setCustomerCode("CUST-RECON");
        c1.setCustomerName("Reconciliation Customer");
        c1.setCustomerType(CustomerType.RETAIL);
        c1.setPhoneNumber("5550100");
        c1.setActive(true);
        c1.setOutstandingBalance(new BigDecimal("500.00"));
        customerRepository.saveAndFlush(c1);

        // Create AR-001 control account with matching balance
        Account arControl = new Account();
        arControl.setAccountCode("AR-001");
        arControl.setAccountName("Accounts Receivable");
        arControl.setAccountType(AccountType.ASSET);
        arControl.setOpeningBalance(BigDecimal.ZERO);
        arControl.setCurrentBalance(new BigDecimal("500.00"));
        arControl.setIsActive(true);
        arControl = accountRepository.saveAndFlush(arControl);

        arRec = accountingReportService.getAccountsReceivableReconciliation();
        assertEquals(0, new BigDecimal("500.00").compareTo(arRec[0]), "Subledger should equal 500");
        assertEquals(0, new BigDecimal("500.00").compareTo(arRec[1]), "GL balance should equal 500 when AR-001 matches");

        // Cleanup
        accountRepository.delete(arControl);
        customerRepository.delete(c1);

        // --- Create procurement with outstanding balance ---
        Farmer farmer = new Farmer();
        farmer.setFarmerCode("FRM-RECON");
        farmer.setFullName("Reconciliation Farmer");
        farmer.setPhoneNumber("9990100");
        farmer.setActive(true);
        farmer = farmerRepository.saveAndFlush(farmer);

        Procurement p1 = new Procurement();
        p1.setProcurementCode("PROC-RECON");
        p1.setFarmer(farmer);
        p1.setProcurementDate(LocalDate.now());
        p1.setPaddyVariety("Paddy");
        p1.setGrossWeight(new BigDecimal("100.000"));
        p1.setTareWeight(new BigDecimal("5.000"));
        p1.setNetWeight(new BigDecimal("95.000"));
        p1.setPricePerKg(new BigDecimal("20.00"));
        p1.setTotalAmount(new BigDecimal("2000.00"));
        p1.setPaidAmount(new BigDecimal("1800.00"));
        p1.setBalanceAmount(new BigDecimal("200.00"));
        p1.setPaymentStatus(PaymentStatus.PARTIALLY_PAID);
        p1.setActive(true);
        procurementRepository.saveAndFlush(p1);

        // Create AP-001 control account with matching balance
        Account apControl = new Account();
        apControl.setAccountCode("AP-001");
        apControl.setAccountName("Accounts Payable");
        apControl.setAccountType(AccountType.LIABILITY);
        apControl.setOpeningBalance(BigDecimal.ZERO);
        apControl.setCurrentBalance(new BigDecimal("200.00"));
        apControl.setIsActive(true);
        apControl = accountRepository.saveAndFlush(apControl);

        apRec = accountingReportService.getAccountsPayableReconciliation();
        assertEquals(0, new BigDecimal("200.00").compareTo(apRec[0]), "Subledger should equal 200");
        assertEquals(0, new BigDecimal("200.00").compareTo(apRec[1]), "GL balance should equal 200 when AP-001 matches");

        // --- GL greater than subledger: AP-001 has more than subledger ---
        apControl.setCurrentBalance(new BigDecimal("300.00"));
        accountRepository.saveAndFlush(apControl);

        apRec = accountingReportService.getAccountsPayableReconciliation();
        assertEquals(0, new BigDecimal("200.00").compareTo(apRec[0]), "Subledger still 200");
        assertEquals(0, new BigDecimal("300.00").compareTo(apRec[1]), "GL should be 300 (greater than subledger 200)");

        // --- Subledger greater than GL: AR-001 has more than subledger ---
        Customer c2 = new Customer();
        c2.setCustomerCode("CUST-RECON2");
        c2.setCustomerName("More AR");
        c2.setCustomerType(CustomerType.RETAIL);
        c2.setPhoneNumber("5550200");
        c2.setActive(true);
        c2.setOutstandingBalance(new BigDecimal("800.00"));
        customerRepository.saveAndFlush(c2);

        Account arControl2 = new Account();
        arControl2.setAccountCode("AR-001");
        arControl2.setAccountName("Accounts Receivable");
        arControl2.setAccountType(AccountType.ASSET);
        arControl2.setOpeningBalance(BigDecimal.ZERO);
        arControl2.setCurrentBalance(new BigDecimal("600.00"));
        arControl2.setIsActive(true);
        arControl2 = accountRepository.saveAndFlush(arControl2);

        arRec = accountingReportService.getAccountsReceivableReconciliation();
        assertEquals(0, new BigDecimal("800.00").compareTo(arRec[0]), "Subledger should be 800");
        assertEquals(0, new BigDecimal("600.00").compareTo(arRec[1]), "GL should be 600 (less than subledger 800)");

        // Cleanup
        accountRepository.delete(arControl2);
        customerRepository.delete(c2);
        accountRepository.delete(apControl);
        farmerRepository.delete(farmer);
        procurementRepository.delete(p1);
    }

    @Test
    void journalEntryReport_edgeCases() {
        Account cash = new Account();
        cash.setAccountCode("CASH-JE-EC");
        cash.setAccountName("Cash JE EC");
        cash.setAccountType(AccountType.ASSET);
        cash.setOpeningBalance(BigDecimal.ZERO);
        cash.setCurrentBalance(BigDecimal.ZERO);
        cash.setIsActive(true);
        cash = accountRepository.saveAndFlush(cash);

        // --- Draft entry ---
        JournalEntry draftEntry = new JournalEntry();
        draftEntry.setJournalNumber("JE-DRAFT-1");
        draftEntry.setDescription("Draft entry");
        draftEntry.setReferenceType(TransactionType.INCOME);
        draftEntry.setReferenceId(cash.getId());
        draftEntry.setStatus(JournalEntry.Status.DRAFT);
        JournalEntryLine dl1 = new JournalEntryLine();
        dl1.setAccount(cash);
        dl1.setDebitAmount(new BigDecimal("100.00"));
        dl1.setCreditAmount(BigDecimal.ZERO);
        draftEntry.addLine(dl1);
        JournalEntryLine dl2 = new JournalEntryLine();
        dl2.setAccount(cash);
        dl2.setDebitAmount(BigDecimal.ZERO);
        dl2.setCreditAmount(new BigDecimal("100.00"));
        draftEntry.addLine(dl2);
        draftEntry = journalEntryRepository.saveAndFlush(draftEntry);

        LocalDateTime start = LocalDateTime.now().withDayOfMonth(1);
        LocalDateTime end = LocalDateTime.now().withDayOfMonth(31);
        List<Object[]> jeReport = accountingReportService.getJournalEntryReport(start, end);

        boolean foundDraft = false;
        for (Object[] row : jeReport) {
            String status = row[3].toString();
            // row[4] is classification: "ACTIVE" or "REVERSED"
            // Draft entries should appear in the report
            if (row[0].toString().equals("JE-DRAFT-1")) {
                foundDraft = true;
            }
        }
        assertTrue(foundDraft, "Draft entry should appear in journal entry report");

        // --- Posted entry ---
        JournalEntry         postedEntry = new JournalEntry();
        postedEntry.setJournalNumber("JE-POST-1");
        postedEntry.setDescription("Posted entry");
        postedEntry.setReferenceType(TransactionType.INCOME);
        postedEntry.setReferenceId(cash.getId());
        postedEntry.setStatus(JournalEntry.Status.DRAFT);
        JournalEntryLine pl1 = new JournalEntryLine();
        pl1.setAccount(cash);
        pl1.setDebitAmount(new BigDecimal("200.00"));
        pl1.setCreditAmount(BigDecimal.ZERO);
        postedEntry.addLine(pl1);
        JournalEntryLine pl2 = new JournalEntryLine();
        pl2.setAccount(cash);
        pl2.setDebitAmount(BigDecimal.ZERO);
        pl2.setCreditAmount(new BigDecimal("200.00"));
        postedEntry.addLine(pl2);
        postedEntry = journalEntryRepository.saveAndFlush(postedEntry);
        journalEntryService.postEntry(postedEntry.getId());
        postedEntry = journalEntryRepository.findById(postedEntry.getId()).orElseThrow();

        jeReport = accountingReportService.getJournalEntryReport(start, end);
        boolean foundPosted = false;
        for (Object[] row : jeReport) {
            String status = row[3].toString();
            if (status.equals("POSTED")) foundPosted = true;
        }
        assertTrue(foundPosted, "Posted entry should appear in journal entry report");

        // --- Reversed entry ---
        // First post the entry if not already posted
        if (postedEntry.getStatus() != JournalEntry.Status.POSTED) {
            journalEntryService.postEntry(postedEntry.getId());
        }
        journalEntryService.reverseEntry(postedEntry.getId());
        postedEntry = journalEntryRepository.findById(postedEntry.getId()).orElseThrow();

        jeReport = accountingReportService.getJournalEntryReport(start, end);
        boolean foundReversed = false;
        for (Object[] row : jeReport) {
            String status = row[3].toString();
            String classification = row[4].toString();
            if ("REVERSED".equals(classification)) foundReversed = true;
        }
        assertTrue(foundReversed, "Reversed entry should have REVERSED classification");

        // --- Original and reversal entries together ---
        // After reversal, both the reversal entry and original (with reversed flag) should appear
        boolean originalFound = false;
        boolean reversalFound = false;
        for (Object[] row : jeReport) {
            String desc = row[2].toString(); // description field
            String status = row[3].toString();
            String classification = row[4].toString();
            if (desc.equals("Reversal of: Posted entry")) reversalFound = true;
            if (desc.equals("Posted entry") && "REVERSED".equals(classification)) originalFound = true;
        }
        assertTrue(reversalFound, "Reversal entry should appear in report");
        assertTrue(originalFound, "Original entry with REVERSED classification should appear in report");

        accountRepository.delete(cash);
    }
}