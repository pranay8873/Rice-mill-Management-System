package com.ricemill.management.customer.controller;

import com.ricemill.management.common.response.ApiResponse;
import com.ricemill.management.common.exception.ResourceNotFoundException;
import com.ricemill.management.customer.dto.request.CustomerRequestDTO;
import com.ricemill.management.customer.dto.request.CustomerUpdateDTO;
import com.ricemill.management.customer.dto.response.CustomerResponseDTO;
import com.ricemill.management.customer.dto.response.CustomerAccountSummaryDTO;
import com.ricemill.management.customer.enums.CustomerType;
import com.ricemill.management.customer.service.CustomerService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/v1/customers")
@RequiredArgsConstructor
@PreAuthorize("isAuthenticated()")
public class CustomerController {

    private final CustomerService customerService;

    @PostMapping
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER', 'OPERATOR')")
    public ResponseEntity<ApiResponse<CustomerResponseDTO>> createCustomer(
            @Valid @RequestBody CustomerRequestDTO request) {

        CustomerResponseDTO customer = customerService.createCustomer(request);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.success(HttpStatus.CREATED, "Customer registered successfully", customer));
    }

    @GetMapping
    public ResponseEntity<ApiResponse<List<CustomerResponseDTO>>> getAllActiveCustomers() {
        List<CustomerResponseDTO> customers = customerService.getAllActiveCustomers();
        return ResponseEntity.ok(ApiResponse.success(HttpStatus.OK, "Customers retrieved successfully", customers));
    }

    @GetMapping("/{id}")
    public ResponseEntity<ApiResponse<CustomerResponseDTO>> getCustomerById(@PathVariable Long id) {
        CustomerResponseDTO customer = customerService.getCustomerById(id);
        return ResponseEntity.ok(ApiResponse.success(HttpStatus.OK, "Customer retrieved successfully", customer));
    }

    @GetMapping("/code/{customerCode}")
    public ResponseEntity<ApiResponse<CustomerResponseDTO>> getCustomerByCode(@PathVariable String customerCode) {
        CustomerResponseDTO customer = customerService.getCustomerByCode(customerCode);
        return ResponseEntity.ok(ApiResponse.success(HttpStatus.OK, "Customer retrieved successfully", customer));
    }

    @PutMapping("/{id}")
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER', 'OPERATOR')")
    public ResponseEntity<ApiResponse<CustomerResponseDTO>> updateCustomer(
            @PathVariable Long id,
            @Valid @RequestBody CustomerUpdateDTO request) {

        CustomerResponseDTO customer = customerService.updateCustomer(id, request);
        return ResponseEntity.ok(ApiResponse.success(HttpStatus.OK, "Customer updated successfully", customer));
    }

    @PatchMapping("/{id}/deactivate")
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER', 'OPERATOR')")
    public ResponseEntity<ApiResponse<CustomerResponseDTO>> deactivateCustomer(@PathVariable Long id) {
        CustomerResponseDTO customer = customerService.deactivateCustomer(id);
        return ResponseEntity.ok(ApiResponse.success(HttpStatus.OK, "Customer deactivated successfully", customer));
    }

    @GetMapping("/search")
    public ResponseEntity<ApiResponse<List<CustomerResponseDTO>>> searchByName(@RequestParam String name) {
        List<CustomerResponseDTO> customers = customerService.searchByName(name);
        return ResponseEntity.ok(ApiResponse.success(HttpStatus.OK, "Customer search completed", customers));
    }

    @GetMapping("/search/phone")
    public ResponseEntity<ApiResponse<CustomerResponseDTO>> searchByPhone(@RequestParam String phoneNumber) {
        CustomerResponseDTO customer = customerService.searchByPhone(phoneNumber);
        return ResponseEntity.ok(ApiResponse.success(HttpStatus.OK, "Customer search completed", customer));
    }

    @GetMapping("/type/{customerType}")
    public ResponseEntity<ApiResponse<List<CustomerResponseDTO>>> filterByType(@PathVariable CustomerType customerType) {
        List<CustomerResponseDTO> customers = customerService.filterByType(customerType);
        return ResponseEntity.ok(ApiResponse.success(HttpStatus.OK, "Customers filtered successfully", customers));
    }

    @GetMapping("/city/{city}")
    public ResponseEntity<ApiResponse<List<CustomerResponseDTO>>> filterByCity(@PathVariable String city) {
        List<CustomerResponseDTO> customers = customerService.filterByCity(city);
        return ResponseEntity.ok(ApiResponse.success(HttpStatus.OK, "Customers filtered successfully", customers));
    }

    @GetMapping("/{id}/account")
    public ResponseEntity<ApiResponse<CustomerAccountSummaryDTO>> getAccountSummary(@PathVariable Long id) {
        CustomerAccountSummaryDTO summary = customerService.getAccountSummary(id);
        return ResponseEntity.ok(ApiResponse.success(HttpStatus.OK, "Account summary retrieved successfully", summary));
    }
}