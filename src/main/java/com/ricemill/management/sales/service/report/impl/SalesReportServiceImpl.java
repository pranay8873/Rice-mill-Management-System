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
        // Use findByOrderDateRangeAndActiveTrue to get orders in date range
        long ordersInRange = orderRepository.findByOrderDateRangeAndActiveTrue(startDate, endDate).size();

        // Calculate totals from the orders in range
        BigDecimal totalSalesAmount = BigDecimal.ZERO;
        BigDecimal totalPaidAmount = BigDecimal.ZERO;
        for (SalesOrder order : orderRepository.findByOrderDateRangeAndActiveTrue(startDate, endDate)) {
            if (order.getTotalAmount() != null) {
                totalSalesAmount = totalSalesAmount.add(order.getTotalAmount());
            }
            if (order.getPaidAmount() != null) {
                totalPaidAmount = totalPaidAmount.add(order.getPaidAmount());
            }
        }
        BigDecimal totalOutstandingAmount = totalSalesAmount.subtract(totalPaidAmount);

        return new SalesSummaryDTO(
                ordersInRange,
                0, // Would need additional queries for status breakdown
                0,
                0,
                totalSalesAmount,
                totalPaidAmount,
                totalOutstandingAmount,
                0
        );
    }

    @Override
    public List<Object[]> getOutstandingOrders() {
        return orderRepository.findOutstandingOrders();
    }

    @Override
    public List<Object[]> getOrderPaymentStatus() {
        // Use a query to find partial paid orders
        return java.util.Collections.emptyList(); // Placeholder
    }
}