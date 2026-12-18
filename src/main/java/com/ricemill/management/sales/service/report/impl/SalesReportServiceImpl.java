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
        long totalOrders = orderRepository.findByActiveTrue().size();
        long confirmedOrders = orderRepository.countByOrderStatusAndActiveTrue(SalesOrderStatus.CONFIRMED);
        long completedOrders = orderRepository.countByOrderStatusAndActiveTrue(SalesOrderStatus.COMPLETED);
        long cancelledOrders = orderRepository.countByOrderStatusAndActiveTrue(SalesOrderStatus.CANCELLED);
        long partiallyPaidOrders = orderRepository.countByPaymentStatusAndActiveTrue(PaymentStatus.PARTIALLY_PAID);

        // Use findByActiveTrue and calculate totals from the list
        List<SalesOrder> allOrders = orderRepository.findByActiveTrue();
        BigDecimal totalSalesAmount = BigDecimal.ZERO;
        BigDecimal totalPaidAmount = BigDecimal.ZERO;
        for (SalesOrder order : allOrders) {
            // Cancelled orders do not contribute to sales totals
            if (order.getOrderStatus() == SalesOrderStatus.CANCELLED) {
                continue;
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

    @Override
    public SalesSummaryDTO getSalesSummaryByDateRange(LocalDate startDate, LocalDate endDate) {
        // Validate date range
        if (startDate == null || endDate == null) {
            throw new IllegalArgumentException("Start date and end date must not be null");
        }
        if (startDate.isAfter(endDate)) {
            throw new IllegalArgumentException("Start date must not be after end date");
        }

        // Fetch orders once to avoid repeated queries
        List<SalesOrder> orders = orderRepository.findByOrderDateRangeAndActiveTrue(startDate, endDate);

        // Handle empty dataset
        if (orders == null || orders.isEmpty()) {
            return new SalesSummaryDTO(
                    0, 0, 0, 0,
                    BigDecimal.ZERO,
                    BigDecimal.ZERO,
                    BigDecimal.ZERO,
                    0
            );
        }

        long totalOrders = orders.size();
        long confirmedOrders = 0;
        long completedOrders = 0;
        long cancelledOrders = 0;
        long partiallyPaidOrders = 0;

        BigDecimal totalSalesAmount = BigDecimal.ZERO;
        BigDecimal totalPaidAmount = BigDecimal.ZERO;

        for (SalesOrder order : orders) {
            // Count status breakdowns
            if (order.getOrderStatus() == SalesOrderStatus.CONFIRMED) {
                confirmedOrders++;
            } else if (order.getOrderStatus() == SalesOrderStatus.COMPLETED) {
                completedOrders++;
            } else if (order.getOrderStatus() == SalesOrderStatus.CANCELLED) {
                cancelledOrders++;
            }
            if (order.getPaymentStatus() == PaymentStatus.PARTIALLY_PAID) {
                partiallyPaidOrders++;
            }

            // Cancelled orders do not contribute to sales totals
            if (order.getOrderStatus() != SalesOrderStatus.CANCELLED) {
                if (order.getTotalAmount() != null) {
                    totalSalesAmount = totalSalesAmount.add(order.getTotalAmount());
                }
                if (order.getPaidAmount() != null) {
                    totalPaidAmount = totalPaidAmount.add(order.getPaidAmount());
                }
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

    @Override
    public List<Object[]> getOutstandingOrders() {
        return orderRepository.findOutstandingOrders();
    }

    @Override
    public List<Object[]> getOrderPaymentStatus() {
        return orderRepository.findOrderPaymentStatus();
    }
}