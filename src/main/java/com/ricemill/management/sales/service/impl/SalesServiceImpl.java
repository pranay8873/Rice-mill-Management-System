package com.ricemill.management.sales.service.impl;

import com.ricemill.management.common.exception.DuplicateItemCodeException;
import com.ricemill.management.common.exception.InsufficientStockException;
import com.ricemill.management.common.exception.ResourceNotFoundException;
import com.ricemill.management.common.response.ApiResponse;
import com.ricemill.management.customer.entity.Customer;
import com.ricemill.management.customer.enums.CustomerType;
import com.ricemill.management.inventory.dto.request.StockOperationRequestDTO;
import com.ricemill.management.inventory.entity.InventoryItem;
import com.ricemill.management.inventory.entity.InventoryTransaction;
import com.ricemill.management.inventory.enums.InventoryCategory;
import com.ricemill.management.inventory.enums.ReferenceType;
import com.ricemill.management.inventory.enums.TransactionType;
import com.ricemill.management.inventory.repository.InventoryItemRepository;
import com.ricemill.management.inventory.repository.InventoryTransactionRepository;
import com.ricemill.management.milling.enums.OwnershipType;
import com.ricemill.management.accounting.entity.Account;
import com.ricemill.management.accounting.entity.JournalEntry;
import com.ricemill.management.accounting.entity.JournalEntryLine;
import com.ricemill.management.accounting.enums.AccountType;

import com.ricemill.management.accounting.repository.AccountRepository;
import com.ricemill.management.accounting.service.JournalEntryService;
import com.ricemill.management.sales.entity.SalesOrder;
import com.ricemill.management.sales.entity.SalesOrderItem;
import com.ricemill.management.sales.entity.SalesPayment;
import com.ricemill.management.sales.enums.PaymentStatus;
import com.ricemill.management.sales.enums.SalesOrderStatus;
import com.ricemill.management.sales.dto.request.SalesOrderRequestDTO;
import com.ricemill.management.sales.dto.request.SalesOrderUpdateDTO;
import com.ricemill.management.sales.dto.request.SalesPaymentRequestDTO;
import com.ricemill.management.sales.dto.request.SalesOrderItemRequestDTO;
import com.ricemill.management.sales.dto.response.SalesOrderResponseDTO;
import com.ricemill.management.sales.dto.response.SalesOrderItemResponseDTO;
import com.ricemill.management.sales.dto.response.SalesOrderSummaryDTO;
import com.ricemill.management.sales.service.SalesService;
import com.ricemill.management.sales.mapper.SalesOrderMapper;
import com.ricemill.management.sales.mapper.SalesOrderItemMapper;
import com.ricemill.management.sales.repository.SalesOrderRepository;
import com.ricemill.management.sales.repository.SalesOrderItemRepository;
import com.ricemill.management.sales.repository.SalesPaymentRepository;
import com.ricemill.management.customer.repository.CustomerRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

@Service
@RequiredArgsConstructor
public class SalesServiceImpl implements SalesService {

    private static final String ORDER_RESOURCE = "SalesOrder";
    private static final String CUSTOMER_RESOURCE = "Customer";
    private static final String ITEM_RESOURCE = "InventoryItem";
    private static final String CODE_PREFIX = "SO";

    private final SalesOrderRepository orderRepository;
    private final SalesOrderItemRepository orderItemRepository;
    private final SalesPaymentRepository salesPaymentRepository;
    private final AccountRepository accountRepository;
    private final JournalEntryService journalEntryService;
    private final com.ricemill.management.accounting.repository.JournalEntryRepository journalEntryRepository;
    private final CustomerRepository customerRepository;
    private final InventoryItemRepository inventoryItemRepository;
    private final InventoryTransactionRepository inventoryTransactionRepository;
    private final SalesOrderMapper salesOrderMapper;
    private final SalesOrderItemMapper salesOrderItemMapper;
    private static final int AMOUNT_SCALE = 2;
    private static final int QUANTITY_SCALE = 3;
    private static final BigDecimal ZERO = BigDecimal.ZERO;

    private static final Object orderLock = new Object();


    @Override
    @Transactional
    public SalesOrderResponseDTO createOrder(SalesOrderRequestDTO request) {
        // 1. Validate customer exists and is active (pessimistic lock for credit-limit safety)
        Customer customer = customerRepository.findByIdAndActiveTrueForUpdate(request.getCustomerId())
                .orElseThrow(() -> ResourceNotFoundException.of(CUSTOMER_RESOURCE, "id", request.getCustomerId()));

        // 2. Validate inventory items exist, are active, and are MILL_OWNED
        for (SalesOrderItemRequestDTO itemDto : request.getItems()) {
            InventoryItem item = inventoryItemRepository.findByIdAndActiveTrue(itemDto.getInventoryItemId())
                    .orElseThrow(() -> ResourceNotFoundException.of(ITEM_RESOURCE, "id", itemDto.getInventoryItemId()));

            OwnershipType resolvedOwnership = item.getOwnershipType();
            if (resolvedOwnership == null) {
                // Legacy rows may have a null ownership type; the entity default is MILL_OWNED.
                resolvedOwnership = OwnershipType.MILL_OWNED;
            }
            if (!resolvedOwnership.equals(OwnershipType.MILL_OWNED)) {
                throw new IllegalArgumentException(
                        "Inventory item '%s' is %s and cannot be sold through the sales module"
                                .formatted(item.getItemCode(), resolvedOwnership));
            }
        }

        // 3. Generate unique order number (concurrency-safe)
        String orderNumber = generateOrderNumber();

        // 4. Build order in DRAFT status
        SalesOrder order = salesOrderMapper.toEntity(request);
        order.setOrderNumber(orderNumber);
        order.setCustomer(customer);
        order.setOrderDate(request.getOrderDate());
        if (request.getDeliveryDate() != null && !request.getDeliveryDate().isEmpty()) {
            order.setDeliveryDate(LocalDate.parse(request.getDeliveryDate()));
        }
        order.setOrderStatus(SalesOrderStatus.DRAFT);
        order.setPaymentStatus(PaymentStatus.UNPAID);
        order.setSubtotal(ZERO);
        order.setDiscountAmount(ZERO);
        order.setTaxAmount(ZERO);
        order.setTotalAmount(ZERO);
        order.setPaidAmount(ZERO);
        order.setOutstandingAmount(ZERO);
        order.setStockDeducted(false);
        order.setNotes(request.getNotes());

        order = orderRepository.save(order);

        // 4. Create order items (no stock deduction for draft)
        BigDecimal subtotal = ZERO;
        for (SalesOrderItemRequestDTO itemDto : request.getItems()) {
            InventoryItem item = inventoryItemRepository.findByIdAndActiveTrue(itemDto.getInventoryItemId())
                    .orElseThrow(() -> ResourceNotFoundException.of(ITEM_RESOURCE, "id", itemDto.getInventoryItemId()));

            SalesOrderItem itemEntity = salesOrderItemMapper.toEntity(itemDto, order);
            itemEntity.setSalesOrder(order);
            itemEntity.setInventoryItem(item);

            // Calculate line total: quantity * unitPrice - discount + tax
            BigDecimal lineTotal = itemEntity.getQuantity().multiply(itemEntity.getUnitPrice())
                    .setScale(AMOUNT_SCALE, RoundingMode.HALF_UP)
                    .subtract(itemEntity.getDiscountAmount() != null ? itemEntity.getDiscountAmount() : ZERO)
                    .setScale(AMOUNT_SCALE, RoundingMode.HALF_UP)
                    .add(itemEntity.getTaxAmount() != null ? itemEntity.getTaxAmount() : ZERO)
                    .setScale(AMOUNT_SCALE, RoundingMode.HALF_UP);

            itemEntity.setLineTotal(lineTotal);
            orderItemRepository.save(itemEntity);
            order.getItems().add(itemEntity);

            subtotal = subtotal.add(itemEntity.getUnitPrice().multiply(itemEntity.getQuantity()))
                    .setScale(AMOUNT_SCALE, RoundingMode.HALF_UP);
        }

        // 5. Calculate order totals
        // Sum of all item-level discounts
        BigDecimal totalItemDiscounts = BigDecimal.ZERO;
        for (SalesOrderItem item : order.getItems()) {
            totalItemDiscounts = totalItemDiscounts.add(item.getDiscountAmount() != null ? item.getDiscountAmount() : ZERO)
                    .setScale(AMOUNT_SCALE, RoundingMode.HALF_UP);
        }

        BigDecimal totalDiscount = request.getDiscountAmount() != null ? request.getDiscountAmount() : ZERO;
        BigDecimal totalTax = BigDecimal.ZERO;
        for (SalesOrderItem item : order.getItems()) {
            totalTax = totalTax.add(item.getTaxAmount() != null ? item.getTaxAmount() : ZERO)
                    .setScale(AMOUNT_SCALE, RoundingMode.HALF_UP);
        }

        order.setSubtotal(subtotal.setScale(AMOUNT_SCALE, RoundingMode.HALF_UP));
        // Item discounts + order discount = total discount
        order.setDiscountAmount(totalItemDiscounts.add(totalDiscount).setScale(AMOUNT_SCALE, RoundingMode.HALF_UP));
        order.setTaxAmount(totalTax);
        BigDecimal calculatedTotal = order.getSubtotal().subtract(order.getDiscountAmount()).add(order.getTaxAmount())
                .setScale(AMOUNT_SCALE, RoundingMode.HALF_UP);
        if (calculatedTotal.compareTo(ZERO) < 0) {
            calculatedTotal = ZERO.setScale(AMOUNT_SCALE, RoundingMode.HALF_UP);
        }
        order.setTotalAmount(calculatedTotal);
        order.setOutstandingAmount(order.getTotalAmount());
        order.setPaymentStatus(PaymentStatus.UNPAID);

        // A DRAFT order does not create an actual receivable, so it must not change the
        // customer's outstanding balance and must not reserve credit. Credit is checked
        // when the order is confirmed (see confirmOrder()).
        order = orderRepository.saveAndFlush(order);

        return salesOrderMapper.toResponse(order);
    }

    @Override
    @Transactional(readOnly = true)
    public List<SalesOrderResponseDTO> getAllOrders() {
        return orderRepository.findByActiveTrue().stream()
                .map(salesOrderMapper::toResponse)
                .toList();
    }

    @Override
    @Transactional(readOnly = true)
    public SalesOrderResponseDTO getOrderById(Long id) {
        return salesOrderMapper.toResponse(orderRepository.findByIdAndActiveTrue(id)
                .orElseThrow(() -> ResourceNotFoundException.of(ORDER_RESOURCE, "id", id)));
    }

    @Override
    @Transactional(readOnly = true)
    public SalesOrderResponseDTO getOrderByNumber(String orderNumber) {
        return salesOrderMapper.toResponse(orderRepository.findByOrderNumber(orderNumber)
                .orElseThrow(() -> ResourceNotFoundException.of(ORDER_RESOURCE, "orderNumber", orderNumber)));
    }

    @Override
    @Transactional
    public SalesOrderResponseDTO updateOrder(Long id, SalesOrderUpdateDTO request) {
        SalesOrder order = orderRepository.findByIdAndActiveTrue(id)
                .orElseThrow(() -> ResourceNotFoundException.of(ORDER_RESOURCE, "id", id));

        // Only DRAFT orders may be edited
        if (!order.getOrderStatus().equals(SalesOrderStatus.DRAFT)) {
            throw new IllegalArgumentException(
                    "Only DRAFT orders may be edited; current status: " + order.getOrderStatus());
        }

        // Sum of all item-level discounts (computed before field updates so the discount
        // recalculation below can reference it).
        BigDecimal totalItemDiscounts = BigDecimal.ZERO;
        for (SalesOrderItem item : order.getItems()) {
            totalItemDiscounts = totalItemDiscounts.add(item.getDiscountAmount() != null ? item.getDiscountAmount() : ZERO)
                    .setScale(AMOUNT_SCALE, RoundingMode.HALF_UP);
        }

        // Update allowed fields
        if (request.getDeliveryDate() != null) {
            order.setDeliveryDate(LocalDate.parse(request.getDeliveryDate()));
        }
        if (request.getDiscountAmount() != null) {
            // Recalculate total discount = item-level discounts + new order-level discount.
            // Only apply when explicitly provided to avoid double-counting item discounts.
            order.setDiscountAmount(totalItemDiscounts.add(request.getDiscountAmount())
                    .setScale(AMOUNT_SCALE, RoundingMode.HALF_UP));
        }
        if (request.getNotes() != null) {
            order.setNotes(request.getNotes());
        }

        // Recalculate totals
        BigDecimal subtotal = ZERO;
        BigDecimal totalTax = ZERO;
        for (SalesOrderItem item : order.getItems()) {
            subtotal = subtotal.add(item.getUnitPrice().multiply(item.getQuantity()))
                    .setScale(AMOUNT_SCALE, RoundingMode.HALF_UP);
            totalTax = totalTax.add(item.getTaxAmount() != null ? item.getTaxAmount() : ZERO)
                    .setScale(AMOUNT_SCALE, RoundingMode.HALF_UP);
        }

        order.setSubtotal(subtotal.setScale(AMOUNT_SCALE, RoundingMode.HALF_UP));
        // Discount amount was already updated above if request.getDiscountAmount() was provided.
        // If not provided, the existing value (item discounts + previous order discount) is retained.
        order.setTaxAmount(totalTax);
        BigDecimal calculatedTotal2 = order.getSubtotal().subtract(order.getDiscountAmount()).add(order.getTaxAmount())
                .setScale(AMOUNT_SCALE, RoundingMode.HALF_UP);
        if (calculatedTotal2.compareTo(ZERO) < 0) {
            calculatedTotal2 = ZERO.setScale(AMOUNT_SCALE, RoundingMode.HALF_UP);
        }
        order.setTotalAmount(calculatedTotal2);
        order.setOutstandingAmount(order.getTotalAmount().subtract(order.getPaidAmount())
                .setScale(AMOUNT_SCALE, RoundingMode.HALF_UP));

        // Update payment status based on paid amount
        if (order.getPaidAmount().compareTo(ZERO) == 0) {
            order.setPaymentStatus(PaymentStatus.UNPAID);
        } else if (order.getPaidAmount().compareTo(order.getTotalAmount()) < 0) {
            order.setPaymentStatus(PaymentStatus.PARTIALLY_PAID);
        } else {
            order.setPaymentStatus(PaymentStatus.PAID);
        }

        order = orderRepository.saveAndFlush(order);
        return salesOrderMapper.toResponse(order);
    }

    @Override
    @Transactional
    public SalesOrderResponseDTO confirmOrder(Long id) {
        // Use pessimistic write lock on the order to prevent concurrent modifications
        SalesOrder order = orderRepository.findByIdAndActiveTrueForUpdate(id)
                .orElseThrow(() -> ResourceNotFoundException.of(ORDER_RESOURCE, "id", id));

        // Prevent duplicate confirmation
        if (Boolean.TRUE.equals(order.getStockDeducted())) {
            throw new IllegalArgumentException(
                    "Order is already confirmed; duplicate confirmation not allowed. Current status: " + order.getOrderStatus());
        }

        // Only DRAFT orders can be confirmed
        if (!order.getOrderStatus().equals(SalesOrderStatus.DRAFT)) {
            throw new IllegalArgumentException(
                    "Only DRAFT orders can be confirmed; current status: " + order.getOrderStatus());
        }

        // Lock the customer for credit-limit safety and balance update.
        Long customerId = order.getCustomer().getId();
        Customer customer = customerRepository.findByIdAndActiveTrueForUpdate(customerId)
                .orElseThrow(() -> ResourceNotFoundException.of(CUSTOMER_RESOURCE, "id", customerId));

        BigDecimal unpaidAmount = order.getOutstandingAmount() == null ? ZERO : order.getOutstandingAmount();

        // Credit-limit check at confirmation (drafts do not reserve credit).
        BigDecimal creditLimit = customer.getCreditLimit();
        if (creditLimit != null && creditLimit.compareTo(ZERO) > 0 && unpaidAmount.compareTo(ZERO) > 0) {
            BigDecimal currentOutstanding = customer.getOutstandingBalance() == null ? ZERO : customer.getOutstandingBalance();
            if (currentOutstanding.add(unpaidAmount).compareTo(creditLimit) > 0) {
                throw new IllegalArgumentException(
                        "Order total (%s) would exceed customer credit limit (%s); current outstanding: %s"
                                .formatted(unpaidAmount, creditLimit, currentOutstanding));
            }
        }

        // Validate all items and stock with pessimistic locking and ownership verification
        for (SalesOrderItem item : order.getItems()) {
            InventoryItem inventoryItem = item.getInventoryItem();

            // Use pessimistic lock on inventory item for stock consistency
            InventoryItem lockedItem = inventoryItemRepository.findByIdAndActiveTrueForUpdate(inventoryItem.getId())
                    .orElseThrow(() -> ResourceNotFoundException.of(ITEM_RESOURCE, "id", inventoryItem.getId()));

            // Verify ownership is MILL_OWNED (legacy null rows default to MILL_OWNED).
            OwnershipType lockedOwnership = lockedItem.getOwnershipType();
            if (lockedOwnership == null) {
                lockedOwnership = OwnershipType.MILL_OWNED;
                lockedItem.setOwnershipType(lockedOwnership);
            }
            if (!lockedOwnership.equals(OwnershipType.MILL_OWNED)) {
                throw new IllegalArgumentException(
                        "Inventory item '%s' is %s and cannot be sold through the sales module"
                                .formatted(lockedItem.getItemCode(), lockedOwnership));
            }

            // Check available stock after acquiring the lock
            if (lockedItem.getCurrentStock().compareTo(item.getQuantity()) < 0) {
                throw new InsufficientStockException(
                        lockedItem.getItemCode(),
                        lockedItem.getCurrentStock(),
                        item.getQuantity());
            }

            // Deduct stock
            lockedItem.setCurrentStock(lockedItem.getCurrentStock().subtract(item.getQuantity())
                    .setScale(QUANTITY_SCALE, RoundingMode.HALF_UP));
            inventoryItemRepository.saveAndFlush(lockedItem);

            // Record STOCK_OUT transaction with ReferenceType.SALE
            InventoryTransaction transaction = new InventoryTransaction();
            transaction.setInventoryItem(lockedItem);
            transaction.setTransactionType(TransactionType.STOCK_OUT);
            transaction.setQuantity(item.getQuantity());
            transaction.setUnitCost(lockedItem.getUnitCost());
            transaction.setTotalCost(item.getQuantity().multiply(lockedItem.getUnitCost()).setScale(AMOUNT_SCALE, RoundingMode.HALF_UP));
            transaction.setTransactionDate(LocalDateTime.now());
            transaction.setReferenceType(ReferenceType.SALE);
            transaction.setReferenceId(order.getId());
            transaction.setNotes("Stock deducted for sales order " + order.getOrderNumber());
            inventoryTransactionRepository.save(transaction);
        }

        // Set stockDeducted to true and confirm order
        order.setStockDeducted(true);
        order.setOrderStatus(SalesOrderStatus.CONFIRMED);
        // Preserve any prepayment recorded against the draft instead of overwriting it with UNPAID.
        if (order.getPaidAmount() == null || order.getPaidAmount().compareTo(ZERO) <= 0) {
            order.setPaymentStatus(PaymentStatus.UNPAID);
        } else if (order.getPaidAmount().compareTo(order.getTotalAmount()) >= 0) {
            order.setPaymentStatus(PaymentStatus.PAID);
        } else {
            order.setPaymentStatus(PaymentStatus.PARTIALLY_PAID);
        }
        order.setOutstandingAmount(unpaidAmount);

        // Increase customer outstanding balance by the unpaid amount (receivable created on confirm).
        BigDecimal currentBalance = customer.getOutstandingBalance() == null ? ZERO : customer.getOutstandingBalance();
        customer.setOutstandingBalance(currentBalance.add(unpaidAmount).setScale(AMOUNT_SCALE, RoundingMode.HALF_UP));
        customerRepository.saveAndFlush(customer);

        // Create accounting journal entry for the sale (required)
        Account arAccount = findAccountByCode("AR-001");
        Account revenueAccount = findAccountByCode("REV-001");
        Account cashAccount = findAccountByCode("CASH-001");

        String journalNumber = "JE-SO-" + order.getOrderNumber();
        JournalEntry entry = journalEntryService.createEntry(journalNumber,
                "Sale: " + order.getOrderNumber(), com.ricemill.management.accounting.enums.TransactionType.ADJUSTMENT, order.getId());

        BigDecimal totalAmount = order.getTotalAmount();
        BigDecimal paidAmount = order.getPaidAmount() != null ? order.getPaidAmount() : ZERO;
        BigDecimal outstanding = order.getOutstandingAmount() != null ? order.getOutstandingAmount() : ZERO;

        // Debit AR for outstanding amount
        if (outstanding.compareTo(ZERO) > 0) {
            JournalEntryLine arLine = new JournalEntryLine();
            arLine.setDebitAmount(outstanding);
            arLine.setCreditAmount(BigDecimal.ZERO);
            arLine.setAccount(arAccount);
            entry.addLine(arLine);
        }

        // Debit Cash for paid amount (prepayment)
        if (paidAmount.compareTo(ZERO) > 0) {
            JournalEntryLine cashLine = new JournalEntryLine();
            cashLine.setDebitAmount(paidAmount);
            cashLine.setCreditAmount(BigDecimal.ZERO);
            cashLine.setAccount(cashAccount);
            entry.addLine(cashLine);
        }

        // Credit Sales Revenue for total amount
        JournalEntryLine revenueLine = new JournalEntryLine();
        revenueLine.setDebitAmount(BigDecimal.ZERO);
        revenueLine.setCreditAmount(totalAmount);
        revenueLine.setAccount(revenueAccount);
        entry.addLine(revenueLine);

        journalEntryRepository.save(entry);
        journalEntryService.postEntry(entry.getId());

        order = orderRepository.saveAndFlush(order);
        return salesOrderMapper.toResponse(order);
    }

    @Override
    @Transactional
    public SalesOrderResponseDTO completeOrder(Long id) {
        SalesOrder order = orderRepository.findByIdAndActiveTrue(id)
                .orElseThrow(() -> ResourceNotFoundException.of(ORDER_RESOURCE, "id", id));

        // Only CONFIRMED or PROCESSING orders can be completed
        if (!order.getOrderStatus().equals(SalesOrderStatus.CONFIRMED)
                && !order.getOrderStatus().equals(SalesOrderStatus.PROCESSING)) {
            throw new IllegalArgumentException(
                    "Only CONFIRMED or PROCESSING orders can be completed; current status: " + order.getOrderStatus());
        }

        // If stock was already deducted during confirmation, do not deduct again
        // Just set status to COMPLETED
        order.setOrderStatus(SalesOrderStatus.COMPLETED);

        // Payment status update based on paid amount
        if (order.getPaidAmount().compareTo(ZERO) == 0) {
            // This shouldn't happen for a completed order, but set default
            order.setPaymentStatus(PaymentStatus.UNPAID);
        } else if (order.getPaidAmount().compareTo(order.getTotalAmount()) == 0) {
            order.setPaymentStatus(PaymentStatus.PAID);
        } else if (order.getPaidAmount().compareTo(order.getTotalAmount()) > 0) {
            // Should not happen, but handle gracefully
            order.setPaymentStatus(PaymentStatus.PAID);
            order.setPaidAmount(order.getTotalAmount());
        } else {
            order.setPaymentStatus(PaymentStatus.PARTIALLY_PAID);
        }

        order = orderRepository.saveAndFlush(order);
        return salesOrderMapper.toResponse(order);
    }

    @Override
    @Transactional
    public SalesOrderResponseDTO cancelOrder(Long id) {
        // Use pessimistic write lock on the order to prevent concurrent cancellation
        SalesOrder order = orderRepository.findByIdAndActiveTrueForUpdate(id)
                .orElseThrow(() -> ResourceNotFoundException.of(ORDER_RESOURCE, "id", id));

        // Only allow cancellation from non-cancelled states
        if (order.getOrderStatus().equals(SalesOrderStatus.CANCELLED)) {
            throw new IllegalArgumentException("Cancelled orders cannot be cancelled again");
        }

        // Do not allow cancellation of COMPLETED orders
        if (order.getOrderStatus().equals(SalesOrderStatus.COMPLETED)) {
            throw new IllegalArgumentException("Completed orders cannot be cancelled");
        }

        // Capture whether this order had created a receivable BEFORE mutating status.
        boolean wasConfirmed = !order.getOrderStatus().equals(SalesOrderStatus.DRAFT);

        // If stock was deducted, restore it exactly once
        if (Boolean.TRUE.equals(order.getStockDeducted())) {
            for (SalesOrderItem item : order.getItems()) {
                InventoryItem inventoryItem = item.getInventoryItem();

                // Lock the item for update
                InventoryItem lockedItem = inventoryItemRepository.findByIdAndActiveTrueForUpdate(inventoryItem.getId())
                        .orElseThrow(() -> ResourceNotFoundException.of(ITEM_RESOURCE, "id", inventoryItem.getId()));

                // Restock the exact amount that was deducted
                lockedItem.setCurrentStock(lockedItem.getCurrentStock().add(item.getQuantity())
                        .setScale(QUANTITY_SCALE, RoundingMode.HALF_UP));
                inventoryItemRepository.saveAndFlush(lockedItem);

                // Record a STOCK_IN transaction with ReferenceType.SALE and cancellation note
                InventoryTransaction transaction = new InventoryTransaction();
                transaction.setInventoryItem(lockedItem);
                transaction.setTransactionType(TransactionType.STOCK_IN);
                transaction.setQuantity(item.getQuantity());
                transaction.setUnitCost(lockedItem.getUnitCost());
                transaction.setTotalCost(item.getQuantity().multiply(lockedItem.getUnitCost()).setScale(AMOUNT_SCALE, RoundingMode.HALF_UP));
                transaction.setTransactionDate(LocalDateTime.now());
                transaction.setReferenceType(ReferenceType.ADJUSTMENT);
                transaction.setReferenceId(order.getId());
                transaction.setNotes("Stock restored on cancellation of sales order " + order.getOrderNumber());
                inventoryTransactionRepository.save(transaction);
            }

            // Mark stock as restored to prevent duplicate restoration
            order.setStockDeducted(false);
        }
        // Do not restore stock for draft orders (nothing was deducted)

        // Set order to CANCELLED
        order.setOrderStatus(SalesOrderStatus.CANCELLED);

        // Only a confirmed (non-draft) order created a receivable; reverse only its
        // remaining outstanding amount. Cancelling an unconfirmed draft must not touch
        // the customer balance.
        BigDecimal cancelledOutstanding = order.getOutstandingAmount() == null ? ZERO : order.getOutstandingAmount();
        if (wasConfirmed && cancelledOutstanding.compareTo(ZERO) > 0) {
            Customer cust = customerRepository.findByIdAndActiveTrueForUpdate(order.getCustomer().getId()).orElse(null);
            if (cust != null) {
                BigDecimal custBalance = cust.getOutstandingBalance() == null ? ZERO : cust.getOutstandingBalance();
                BigDecimal newBalance = custBalance.subtract(cancelledOutstanding).setScale(AMOUNT_SCALE, RoundingMode.HALF_UP);
                cust.setOutstandingBalance(newBalance);
                customerRepository.saveAndFlush(cust);
            }
        }

        // Create accounting reversal for cancelled confirmed order
        // The reversal is handled by the journalEntryService.reverseEntry() which posts atomically
        if (wasConfirmed) {
            List<JournalEntry> entries = journalEntryRepository.findByReferenceTypeAndReferenceId(
                com.ricemill.management.accounting.enums.TransactionType.ADJUSTMENT, order.getId());
            String orderJournalNumber = "JE-SO-" + order.getOrderNumber();
            String paymentJournalPrefix = "JE-PAY-" + order.getOrderNumber() + "-";
            for (JournalEntry je : entries) {
                String jn = je.getJournalNumber();
                boolean belongsToOrder = jn != null
                        && (jn.equals(orderJournalNumber) || jn.startsWith(paymentJournalPrefix));
                if (belongsToOrder
                        && je.getStatus() == JournalEntry.Status.POSTED
                        && !Boolean.TRUE.equals(je.getReversed())) {
                    journalEntryService.reverseEntry(je.getId());
                }
            }
        }

        // Do not deduct stock again; just mark as cancelled
        order = orderRepository.saveAndFlush(order);
        return salesOrderMapper.toResponse(order);
    }

    @Override
    @Transactional
    public SalesPayment recordPayment(Long id, SalesPaymentRequestDTO payment) {
        // Use pessimistic write lock to prevent concurrent overpayment
        SalesOrder order = orderRepository.findByIdAndActiveTrueForUpdate(id)
                .orElseThrow(() -> ResourceNotFoundException.of(ORDER_RESOURCE, "id", id));

        // Reject payment on cancelled orders
        if (order.getOrderStatus().equals(SalesOrderStatus.CANCELLED)) {
            throw new IllegalArgumentException("Cannot record payment on a cancelled order");
        }

        BigDecimal paymentAmount = payment.getAmount();

        // Reject zero or negative payments
        if (paymentAmount.compareTo(ZERO) <= 0) {
            throw new IllegalArgumentException("Payment amount must be greater than zero");
        }

        // Reject payments greater than outstanding amount
        BigDecimal outstanding = order.getOutstandingAmount();
        if (paymentAmount.compareTo(outstanding) > 0) {
            throw new IllegalArgumentException(
                    "Payment amount (%s) exceeds outstanding amount (%s)".formatted(paymentAmount, outstanding));
        }

        // Record the payment in the payment ledger using repository
        SalesPayment salesPayment = new SalesPayment();
        salesPayment.setSalesOrder(order);
        salesPayment.setAmount(paymentAmount);
        salesPayment.setPaymentDate(LocalDateTime.now());
        salesPayment.setNotes(payment.getNotes());
        salesPayment = salesPaymentRepository.save(salesPayment);

        // Update order paid amount and outstanding in one transaction
        order.setPaidAmount(order.getPaidAmount().add(paymentAmount)
                .setScale(AMOUNT_SCALE, RoundingMode.HALF_UP));

        // Calculate outstanding and update payment status
        BigDecimal newOutstanding = order.getTotalAmount().subtract(order.getPaidAmount())
                .setScale(AMOUNT_SCALE, RoundingMode.HALF_UP);
        order.setOutstandingAmount(newOutstanding);

        if (order.getPaidAmount().compareTo(ZERO) == 0) {
            order.setPaymentStatus(PaymentStatus.UNPAID);
        } else if (order.getPaidAmount().compareTo(order.getTotalAmount()) == 0) {
            order.setPaymentStatus(PaymentStatus.PAID);
        } else if (order.getPaidAmount().compareTo(order.getTotalAmount()) < 0) {
            order.setPaymentStatus(PaymentStatus.PARTIALLY_PAID);
        }

        order = orderRepository.saveAndFlush(order);

        // Reduce customer outstanding balance by the payment amount
        // (only when the order has already created a receivable - confirmed/processing/completed)
        // A draft payment is a prepayment and must not touch the customer balance.
        if (!order.getOrderStatus().equals(SalesOrderStatus.DRAFT)) {
            Customer cust = customerRepository.findByIdAndActiveTrueForUpdate(order.getCustomer().getId()).orElse(null);
            if (cust != null) {
                BigDecimal custBalance = cust.getOutstandingBalance() == null ? ZERO : cust.getOutstandingBalance();
                BigDecimal newBalance = custBalance.subtract(paymentAmount).setScale(AMOUNT_SCALE, RoundingMode.HALF_UP);
                cust.setOutstandingBalance(newBalance);
                customerRepository.saveAndFlush(cust);
            }
        }

        // Create accounting journal entry for the payment (required)
        Account cashAccount = findAccountByCode("CASH-001");
        Account arAccount = findAccountByCode("AR-001");
        Account advancesAccount = findAccountByCode("ADV-001");

        String journalNumber = "JE-PAY-" + order.getOrderNumber() + "-" + System.currentTimeMillis();
        JournalEntry entry = journalEntryService.createEntry(journalNumber,
                "Payment for: " + order.getOrderNumber(), com.ricemill.management.accounting.enums.TransactionType.ADJUSTMENT, order.getId());

        JournalEntryLine debitLine = new JournalEntryLine();
        debitLine.setDebitAmount(paymentAmount);
        debitLine.setCreditAmount(BigDecimal.ZERO);
        debitLine.setAccount(cashAccount);
        entry.addLine(debitLine);

        if (!order.getOrderStatus().equals(SalesOrderStatus.DRAFT)) {
            JournalEntryLine creditLine = new JournalEntryLine();
            creditLine.setDebitAmount(BigDecimal.ZERO);
            creditLine.setCreditAmount(paymentAmount);
            creditLine.setAccount(arAccount);
            entry.addLine(creditLine);
        } else {
            // Draft order payment is a customer advance (liability)
            JournalEntryLine creditLine = new JournalEntryLine();
            creditLine.setDebitAmount(BigDecimal.ZERO);
            creditLine.setCreditAmount(paymentAmount);
            creditLine.setAccount(advancesAccount);
            entry.addLine(creditLine);
        }

        journalEntryRepository.save(entry);
        journalEntryService.postEntry(entry.getId());

        return salesPayment;
    }

    @Override
    @Transactional(readOnly = true)
    public List<SalesOrderResponseDTO> getOrdersByCustomer(Long customerId) {
        return orderRepository.findByCustomerId(customerId).stream()
                .map(salesOrderMapper::toResponse)
                .toList();
    }

    @Override
    @Transactional(readOnly = true)
    public List<SalesOrderResponseDTO> getOrdersByStatus(SalesOrderStatus status) {
        return orderRepository.findByOrderStatus(status).stream()
                .map(salesOrderMapper::toResponse)
                .toList();
    }

    @Override
    @Transactional(readOnly = true)
    public List<SalesOrderResponseDTO> getOrdersByPaymentStatus(PaymentStatus paymentStatus) {
        return orderRepository.findByPaymentStatus(paymentStatus).stream()
                .map(salesOrderMapper::toResponse)
                .toList();
    }

    @Override
    @Transactional(readOnly = true)
    public List<SalesOrderResponseDTO> getOrdersByDateRange(LocalDate startDate, LocalDate endDate) {
        return orderRepository.findByOrderDateRange(startDate, endDate).stream()
                .map(salesOrderMapper::toResponse)
                .toList();
    }

    @Override
    public List<SalesOrderResponseDTO> searchOrders(String keyword) {
        if (keyword == null || keyword.isBlank()) {
            return getAllOrders();
        }
        return orderRepository.searchByKeyword(keyword.trim()).stream()
                .map(salesOrderMapper::toResponse)
                .toList();
    }

    @Override
    @Transactional(readOnly = true)
    public SalesOrderSummaryDTO getOrderSummary(Long id) {
        SalesOrder order = orderRepository.findByIdAndActiveTrue(id)
                .orElseThrow(() -> ResourceNotFoundException.of(ORDER_RESOURCE, "id", id));

        return new SalesOrderSummaryDTO(
                order.getId(),
                order.getOrderNumber(),
                order.getOrderDate(),
                order.getOrderStatus(),
                order.getPaymentStatus(),
                order.getTotalAmount(),
                order.getPaidAmount(),
                order.getOutstandingAmount(),
                order.getCustomer() != null ? order.getCustomer().getCreditLimit().subtract(order.getCustomer().getOutstandingBalance()) : null,
                order.getCustomer() != null ? order.getCustomer().getCustomerName() : null,
                order.getCustomer() != null ? order.getCustomer().getCustomerType() : null
        );
    }

    private Account findAccountByCode(String accountCode) {
        return accountRepository.findByAccountCode(accountCode)
                .orElseThrow(() -> new IllegalArgumentException("Account not found: " + accountCode));
    }

    /**
     * Generates a unique order number (e.g. SO000001) using a concurrency-safe strategy.
     * Uses database-level locking to prevent duplicates in race conditions.
     */
    private String generateOrderNumber() {
        synchronized (orderLock) {
            long sequence = orderRepository
                    .findTopByOrderNumberStartingWithOrderByOrderNumberDesc(CODE_PREFIX)
                    .map(item -> {
                        try {
                            return Long.parseLong(item.getOrderNumber().substring(CODE_PREFIX.length()));
                        } catch (Exception e) {
                            return 0L;
                        }
                    })
                    .orElse(0L);

            String candidate = "%s%06d".formatted(CODE_PREFIX, sequence + 1);
            // Double-check database to ensure uniqueness
            while (orderRepository.existsByOrderNumber(candidate)) {
                candidate = "%s%06d".formatted(CODE_PREFIX, ++sequence);
            }
            return candidate;
        }
    }
}
