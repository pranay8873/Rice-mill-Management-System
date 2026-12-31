package com.ricemill.management.sales.service.report.impl;

import com.ricemill.management.sales.service.report.SalesReportService;
import com.ricemill.management.sales.dto.report.SalesSummaryDTO;
import com.ricemill.management.sales.entity.SalesOrder;
import com.ricemill.management.sales.enums.PaymentStatus;
import com.ricemill.management.sales.enums.SalesOrderStatus;
import com.ricemill.management.sales.repository.SalesOrderRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class SalesReportServiceImpl implements SalesReportService {

    private static final int AMOUNT_SCALE = 2;

    private final SalesOrderRepository orderRepository;

    @Override
    public SalesSummaryDTO getSalesSummary() {
        List<SalesOrder> allOrders = orderRepository.findByActiveTrue();
        return summarizeOrders(allOrders);
    }

    @Override
    public SalesSummaryDTO getSalesSummaryByDateRange(LocalDate startDate, LocalDate endDate) {
        // Validate date range
        if (startDate == null || endDate == null) {
            throw new IllegalArgumentException("Start date and end date must not be null");
        }
        if (startDate.isAfter(endDate)) {
            throw new IllegalArgumentException("Start date must not be after end date");
        }

        List<SalesOrder> orders = orderRepository.findByOrderDateRangeAndActiveTrue(startDate, endDate);
        return summarizeOrders(orders);
    }

    private SalesSummaryDTO summarizeOrders(List<SalesOrder> orders) {
        if (orders == null || orders.isEmpty()) {
            return new SalesSummaryDTO(
                    0, 0, 0, 0,
                    BigDecimal.ZERO,
                    BigDecimal.ZERO,
                    BigDecimal.ZERO,
                    0
            );
        }

        long totalOrders = 0;
        long confirmedOrders = 0;
        long completedOrders = 0;
        long cancelledOrders = 0;
        long partiallyPaidOrders = 0;

        BigDecimal totalSalesAmount = BigDecimal.ZERO;
        BigDecimal totalPaidAmount = BigDecimal.ZERO;

        for (SalesOrder order : orders) {
            SalesOrderStatus status = order.getOrderStatus();
            if (status == SalesOrderStatus.CONFIRMED) {
                confirmedOrders++;
            } else if (status == SalesOrderStatus.COMPLETED) {
                completedOrders++;
            } else if (status == SalesOrderStatus.CANCELLED) {
                cancelledOrders++;
            }

            // Exclude DRAFT and CANCELLED orders from recognized sales counts and totals
            if (!isRecognizedSale(status)) {
                continue;
            }

            totalOrders++;
            if (order.getPaymentStatus() == PaymentStatus.PARTIALLY_PAID) {
                partiallyPaidOrders++;
            }
            if (order.getTotalAmount() != null) {
                totalSalesAmount = totalSalesAmount.add(order.getTotalAmount());
            }
            if (order.getPaidAmount() != null) {
                totalPaidAmount = totalPaidAmount.add(order.getPaidAmount());
            }
        }

        BigDecimal totalOutstandingAmount = totalSalesAmount.subtract(totalPaidAmount);

        return new SalesSummaryDTO(
                totalOrders,
                confirmedOrders,
                completedOrders,
                cancelledOrders,
                totalSalesAmount,
                totalPaidAmount,
                totalOutstandingAmount,
                partiallyPaidOrders
        );
    }

    private boolean isRecognizedSale(SalesOrderStatus status) {
        return status != null
                && status != SalesOrderStatus.DRAFT
                && status != SalesOrderStatus.CANCELLED;
    }

    @Override
    public List<Object[]> getOutstandingOrders() {
        return orderRepository.findOutstandingOrders();
    }

    @Override
    public List<Object[]> getOrderPaymentStatus() {
        return orderRepository.findOrderPaymentStatus();
    }
}