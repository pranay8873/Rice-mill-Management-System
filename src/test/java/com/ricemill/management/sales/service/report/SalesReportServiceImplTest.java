package com.ricemill.management.sales.service.report;

import com.ricemill.management.sales.dto.report.SalesSummaryDTO;
import com.ricemill.management.sales.entity.SalesOrder;
import com.ricemill.management.sales.enums.PaymentStatus;
import com.ricemill.management.sales.enums.SalesOrderStatus;
import com.ricemill.management.sales.repository.SalesOrderRepository;
import com.ricemill.management.sales.service.report.impl.SalesReportServiceImpl;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class SalesReportServiceImplTest {

    @Mock
    private SalesOrderRepository orderRepository;

    @InjectMocks
    private SalesReportServiceImpl salesReportService;

    private SalesOrder order(SalesOrderStatus status, PaymentStatus paymentStatus,
                             String total, String paid) {
        SalesOrder o = new SalesOrder();
        o.setOrderStatus(status);
        o.setPaymentStatus(paymentStatus);
        o.setTotalAmount(new BigDecimal(total));
        o.setPaidAmount(new BigDecimal(paid));
        o.setOutstandingAmount(new BigDecimal(total).subtract(new BigDecimal(paid)));
        o.setActive(true);
        return o;
    }

    @Test
    void getSalesSummary_excludesDraftAndCancelledFromRecognizedTotals() {
        when(orderRepository.findByActiveTrue()).thenReturn(List.of(
                order(SalesOrderStatus.DRAFT, PaymentStatus.UNPAID, "500.00", "0.00"),
                order(SalesOrderStatus.CONFIRMED, PaymentStatus.PARTIALLY_PAID, "1000.00", "400.00"),
                order(SalesOrderStatus.COMPLETED, PaymentStatus.PAID, "2000.00", "2000.00"),
                order(SalesOrderStatus.CANCELLED, PaymentStatus.UNPAID, "700.00", "0.00")
        ));

        SalesSummaryDTO summary = salesReportService.getSalesSummary();

        assertEquals(2L, summary.getTotalOrders());
        assertEquals(1L, summary.getConfirmedOrders());
        assertEquals(1L, summary.getCompletedOrders());
        assertEquals(1L, summary.getCancelledOrders());
        assertEquals(1L, summary.getPartiallyPaidOrders());
        assertEquals(0, summary.getTotalSalesAmount().compareTo(new BigDecimal("3000.00")));
        assertEquals(0, summary.getTotalPaidAmount().compareTo(new BigDecimal("2400.00")));
        assertEquals(0, summary.getTotalOutstandingAmount().compareTo(new BigDecimal("600.00")));
    }

    @Test
    void getSalesSummaryByDateRange_excludesDraftAndCancelledFromRecognizedTotals() {
        LocalDate start = LocalDate.of(2026, 1, 1);
        LocalDate end = LocalDate.of(2026, 1, 31);
        when(orderRepository.findByOrderDateRangeAndActiveTrue(start, end)).thenReturn(List.of(
                order(SalesOrderStatus.DRAFT, PaymentStatus.UNPAID, "300.00", "0.00"),
                order(SalesOrderStatus.PROCESSING, PaymentStatus.UNPAID, "800.00", "0.00"),
                order(SalesOrderStatus.CANCELLED, PaymentStatus.UNPAID, "200.00", "0.00")
        ));

        SalesSummaryDTO summary = salesReportService.getSalesSummaryByDateRange(start, end);

        assertEquals(1L, summary.getTotalOrders());
        assertEquals(0L, summary.getConfirmedOrders());
        assertEquals(0L, summary.getCompletedOrders());
        assertEquals(1L, summary.getCancelledOrders());
        assertEquals(0, summary.getTotalSalesAmount().compareTo(new BigDecimal("800.00")));
        assertEquals(0, summary.getTotalPaidAmount().compareTo(BigDecimal.ZERO));
        assertEquals(0, summary.getTotalOutstandingAmount().compareTo(new BigDecimal("800.00")));
    }

    @Test
    void getSalesSummaryByDateRange_rejectsReversedDates() {
        assertThrows(IllegalArgumentException.class, () ->
                salesReportService.getSalesSummaryByDateRange(
                        LocalDate.of(2026, 2, 1),
                        LocalDate.of(2026, 1, 1)));
    }
}
