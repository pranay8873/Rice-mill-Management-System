package com.ricemill.management.sales.service;

import com.ricemill.management.customer.entity.Customer;
import com.ricemill.management.inventory.entity.InventoryItem;
import com.ricemill.management.sales.enums.PaymentStatus;
import com.ricemill.management.sales.enums.SalesOrderStatus;
import com.ricemill.management.sales.dto.request.SalesOrderRequestDTO;
import com.ricemill.management.sales.dto.request.SalesOrderUpdateDTO;
import com.ricemill.management.sales.dto.request.SalesPaymentRequestDTO;
import com.ricemill.management.sales.dto.response.SalesOrderResponseDTO;
import com.ricemill.management.sales.dto.response.SalesOrderItemResponseDTO;
import com.ricemill.management.sales.dto.response.SalesOrderSummaryDTO;
import com.ricemill.management.sales.entity.SalesPayment;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

/** Service interface for sales order operations. */
public interface SalesService {

    SalesOrderResponseDTO createOrder(SalesOrderRequestDTO request);

    List<SalesOrderResponseDTO> getAllOrders();

    SalesOrderResponseDTO getOrderById(Long id);

    SalesOrderResponseDTO getOrderByNumber(String orderNumber);

    SalesOrderResponseDTO updateOrder(Long id, SalesOrderUpdateDTO request);

    SalesOrderResponseDTO confirmOrder(Long id);

    SalesOrderResponseDTO completeOrder(Long id);

    SalesOrderResponseDTO cancelOrder(Long id);

    SalesPayment recordPayment(Long id, SalesPaymentRequestDTO payment);

    List<SalesOrderResponseDTO> getOrdersByCustomer(Long customerId);

    List<SalesOrderResponseDTO> getOrdersByStatus(SalesOrderStatus status);

    List<SalesOrderResponseDTO> getOrdersByPaymentStatus(PaymentStatus paymentStatus);

    List<SalesOrderResponseDTO> getOrdersByDateRange(LocalDate startDate, LocalDate endDate);

    List<SalesOrderResponseDTO> searchOrders(String keyword);

    SalesOrderSummaryDTO getOrderSummary(Long id);
}