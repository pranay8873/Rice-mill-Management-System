package com.ricemill.management.sales.controller;

import com.ricemill.management.common.response.ApiResponse;
import com.ricemill.management.common.exception.InsufficientStockException;
import com.ricemill.management.common.exception.ResourceNotFoundException;
import com.ricemill.management.customer.entity.Customer;
import com.ricemill.management.sales.enums.PaymentStatus;
import com.ricemill.management.sales.enums.SalesOrderStatus;
import com.ricemill.management.sales.dto.request.SalesOrderRequestDTO;
import com.ricemill.management.sales.dto.request.SalesOrderUpdateDTO;
import com.ricemill.management.sales.dto.request.SalesPaymentRequestDTO;
import com.ricemill.management.sales.dto.response.SalesOrderResponseDTO;
import com.ricemill.management.sales.dto.response.SalesOrderItemResponseDTO;
import com.ricemill.management.sales.dto.response.SalesOrderSummaryDTO;
import com.ricemill.management.sales.service.SalesService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/v1/sales")
@RequiredArgsConstructor
@PreAuthorize("isAuthenticated()")
public class SalesController {

    private final SalesService salesService;

    /** POST /api/v1/sales/orders - Create draft order */
    @PostMapping("/orders")
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER', 'OPERATOR')")
    public ResponseEntity<ApiResponse<SalesOrderResponseDTO>> createOrder(
            @Valid @RequestBody SalesOrderRequestDTO request) {

        SalesOrderResponseDTO order = salesService.createOrder(request);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.success(HttpStatus.CREATED, "Sales order created successfully", order));
    }

    /** GET /api/v1/sales/orders - Get all orders */
    @GetMapping("/orders")
    public ResponseEntity<ApiResponse<List<SalesOrderResponseDTO>>> getAllOrders() {
        List<SalesOrderResponseDTO> orders = salesService.getAllOrders();
        return ResponseEntity.ok(ApiResponse.success(HttpStatus.OK, "Orders retrieved successfully", orders));
    }

    /** GET /api/v1/sales/orders/{id} - Get order by ID */
    @GetMapping("/orders/{id}")
    public ResponseEntity<ApiResponse<SalesOrderResponseDTO>> getOrderById(@PathVariable Long id) {
        SalesOrderResponseDTO order = salesService.getOrderById(id);
        return ResponseEntity.ok(ApiResponse.success(HttpStatus.OK, "Order retrieved successfully", order));
    }

    /** GET /api/v1/sales/orders/number/{orderNumber} - Get by order number */
    @GetMapping("/orders/number/{orderNumber}")
    public ResponseEntity<ApiResponse<SalesOrderResponseDTO>> getOrderByNumber(@PathVariable String orderNumber) {
        SalesOrderResponseDTO order = salesService.getOrderByNumber(orderNumber);
        return ResponseEntity.ok(ApiResponse.success(HttpStatus.OK, "Order retrieved successfully", order));
    }

    /** PUT /api/v1/sales/orders/{id} - Update draft order */
    @PutMapping("/orders/{id}")
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER', 'OPERATOR')")
    public ResponseEntity<ApiResponse<SalesOrderResponseDTO>> updateOrder(
            @PathVariable Long id,
            @Valid @RequestBody SalesOrderUpdateDTO request) {

        SalesOrderResponseDTO order = salesService.updateOrder(id, request);
        return ResponseEntity.ok(ApiResponse.success(HttpStatus.OK, "Order updated successfully", order));
    }

    /** PATCH /api/v1/sales/orders/{id}/confirm - Confirm order and deduct stock */
    @PatchMapping("/orders/{id}/confirm")
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER', 'OPERATOR')")
    public ResponseEntity<ApiResponse<SalesOrderResponseDTO>> confirmOrder(@PathVariable Long id) {
        SalesOrderResponseDTO order = salesService.confirmOrder(id);
        return ResponseEntity.ok(ApiResponse.success(HttpStatus.OK, "Order confirmed successfully", order));
    }

    /** PATCH /api/v1/sales/orders/{id}/complete - Complete order */
    @PatchMapping("/orders/{id}/complete")
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER', 'OPERATOR')")
    public ResponseEntity<ApiResponse<SalesOrderResponseDTO>> completeOrder(@PathVariable Long id) {
        SalesOrderResponseDTO order = salesService.completeOrder(id);
        return ResponseEntity.ok(ApiResponse.success(HttpStatus.OK, "Order completed successfully", order));
    }

    /** PATCH /api/v1/sales/orders/{id}/cancel - Cancel order */
    @PatchMapping("/orders/{id}/cancel")
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER', 'OPERATOR')")
    public ResponseEntity<ApiResponse<SalesOrderResponseDTO>> cancelOrder(@PathVariable Long id) {
        SalesOrderResponseDTO order = salesService.cancelOrder(id);
        return ResponseEntity.ok(ApiResponse.success(HttpStatus.OK, "Order cancelled successfully", order));
    }

    /** POST /api/v1/sales/orders/{id}/payments - Record payment */
    @PostMapping("/orders/{id}/payments")
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER', 'OPERATOR')")
    public ResponseEntity<ApiResponse<SalesOrderResponseDTO>> recordPayment(
            @PathVariable Long id,
            @Valid @RequestBody SalesPaymentRequestDTO payment) {

        salesService.recordPayment(id, payment);
        SalesOrderResponseDTO order = salesService.getOrderById(id);
        return ResponseEntity.ok(ApiResponse.success(HttpStatus.OK, "Payment recorded successfully", order));
    }

    /** GET /api/v1/sales/orders/customer/{customerId} - Get customer orders */
    @GetMapping("/orders/customer/{customerId}")
    public ResponseEntity<ApiResponse<List<SalesOrderResponseDTO>>> getOrdersByCustomer(
            @PathVariable Long customerId) {

        List<SalesOrderResponseDTO> orders = salesService.getOrdersByCustomer(customerId);
        return ResponseEntity.ok(ApiResponse.success(HttpStatus.OK, "Customer orders retrieved successfully", orders));
    }

    /** GET /api/v1/sales/orders/status/{status} - Filter by order status */
    @GetMapping("/orders/status/{status}")
    public ResponseEntity<ApiResponse<List<SalesOrderResponseDTO>>> getOrdersByStatus(
            @PathVariable SalesOrderStatus status) {

        List<SalesOrderResponseDTO> orders = salesService.getOrdersByStatus(status);
        return ResponseEntity.ok(ApiResponse.success(HttpStatus.OK, "Orders filtered by status successfully", orders));
    }

    /** GET /api/v1/sales/orders/payment-status/{status} - Filter by payment status */
    @GetMapping("/orders/payment-status/{status}")
    public ResponseEntity<ApiResponse<List<SalesOrderResponseDTO>>> getOrdersByPaymentStatus(
            @PathVariable PaymentStatus status) {

        List<SalesOrderResponseDTO> orders = salesService.getOrdersByPaymentStatus(status);
        return ResponseEntity.ok(ApiResponse.success(HttpStatus.OK, "Orders filtered by payment status successfully", orders));
    }

    /** GET /api/v1/sales/orders/date-range - Get orders by date range */
    @GetMapping("/orders/date-range")
    public ResponseEntity<ApiResponse<List<SalesOrderResponseDTO>>> getOrdersByDateRange(
            @RequestParam("startDate") String startDateStr,
            @RequestParam("endDate") String endDateStr) {

        java.time.LocalDate startDate = java.time.LocalDate.parse(startDateStr);
        java.time.LocalDate endDate = java.time.LocalDate.parse(endDateStr);
        List<SalesOrderResponseDTO> orders = salesService.getOrdersByDateRange(startDate, endDate);
        return ResponseEntity.ok(ApiResponse.success(HttpStatus.OK, "Orders retrieved by date range successfully", orders));
    }

    /** GET /api/v1/sales/orders/search - Search orders */
    @GetMapping("/orders/search")
    public ResponseEntity<ApiResponse<List<SalesOrderResponseDTO>>> searchOrders(
            @RequestParam("keyword") String keyword) {

        List<SalesOrderResponseDTO> orders = salesService.searchOrders(keyword);
        return ResponseEntity.ok(ApiResponse.success(HttpStatus.OK, "Orders searched successfully", orders));
    }

    /** GET /api/v1/sales/orders/{id}/summary - Get order summary */
    @GetMapping("/orders/{id}/summary")
    public ResponseEntity<ApiResponse<SalesOrderSummaryDTO>> getOrderSummary(@PathVariable Long id) {
        SalesOrderSummaryDTO summary = salesService.getOrderSummary(id);
        return ResponseEntity.ok(ApiResponse.success(HttpStatus.OK, "Order summary retrieved successfully", summary));
    }
}