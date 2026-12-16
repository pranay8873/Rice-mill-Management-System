package com.ricemill.management.customer.service;

import com.ricemill.management.customer.dto.request.CustomerRequestDTO;
import com.ricemill.management.customer.dto.request.CustomerUpdateDTO;
import com.ricemill.management.customer.dto.response.CustomerResponseDTO;
import com.ricemill.management.customer.dto.response.CustomerAccountSummaryDTO;
import com.ricemill.management.customer.enums.CustomerType;
import java.util.List;

public interface CustomerService {

    CustomerResponseDTO createCustomer(CustomerRequestDTO request);

    List<CustomerResponseDTO> getAllActiveCustomers();

    CustomerResponseDTO getCustomerById(Long id);

    CustomerResponseDTO getCustomerByCode(String customerCode);

    CustomerResponseDTO updateCustomer(Long id, CustomerUpdateDTO request);

    CustomerResponseDTO deactivateCustomer(Long id);

    List<CustomerResponseDTO> searchByName(String name);

    CustomerResponseDTO searchByPhone(String phoneNumber);

    List<CustomerResponseDTO> filterByType(CustomerType customerType);

    List<CustomerResponseDTO> filterByCity(String city);

    boolean existsById(Long id);

    boolean existsByCustomerCode(String customerCode);

    boolean existsByPhoneNumber(String phoneNumber);

    CustomerAccountSummaryDTO getAccountSummary(Long id);
}