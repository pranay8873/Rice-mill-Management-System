package com.ricemill.management.customer.service.impl;

import com.ricemill.management.common.exception.DuplicatePhoneNumberException;
import com.ricemill.management.common.exception.DuplicateGstNumberException;
import com.ricemill.management.common.exception.ResourceNotFoundException;
import com.ricemill.management.common.response.ApiResponse;
import com.ricemill.management.customer.dto.request.CustomerRequestDTO;
import com.ricemill.management.customer.dto.request.CustomerUpdateDTO;
import com.ricemill.management.customer.dto.response.CustomerResponseDTO;
import com.ricemill.management.customer.dto.response.CustomerAccountSummaryDTO;
import com.ricemill.management.customer.entity.Customer;
import com.ricemill.management.customer.enums.CustomerType;
import com.ricemill.management.customer.mapper.CustomerMapper;
import com.ricemill.management.customer.repository.CustomerRepository;
import com.ricemill.management.customer.service.CustomerService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.List;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
@Transactional
public class CustomerServiceImpl implements CustomerService {

    private static final String CUSTOMER_RESOURCE = "Customer";

    private final CustomerRepository customerRepository;
    private final CustomerMapper customerMapper;
    private static final String CUSTOMER_CODE_PREFIX = "CUST";

    @Override
    public CustomerResponseDTO createCustomer(CustomerRequestDTO request) {
        if (customerRepository.existsByPhoneNumber(request.getPhoneNumber())) {
            throw new DuplicatePhoneNumberException(request.getPhoneNumber());
        }

        if (customerRepository.existsByGstNumber(request.getGstNumber())) {
            throw new DuplicateGstNumberException(request.getGstNumber());
        }

        Customer customer = customerMapper.toEntity(request);
        customer.setCustomerCode(generateCustomerCode());

        Customer savedCustomer = customerRepository.save(customer);
        return customerMapper.toResponse(savedCustomer);
    }

    @Override
    public List<CustomerResponseDTO> getAllActiveCustomers() {
        return customerRepository.findByActiveTrue().stream()
                .map(customerMapper::toResponse)
                .toList();
    }

    @Override
    public CustomerResponseDTO getCustomerById(Long id) {
        return customerMapper.toResponse(findCustomerById(id));
    }

    @Override
    public CustomerResponseDTO getCustomerByCode(String customerCode) {
        return customerMapper.toResponse(findCustomerByCode(customerCode));
    }

    @Override
    public CustomerResponseDTO updateCustomer(Long id, CustomerUpdateDTO request) {
        Customer customer = findCustomerById(id);

        if (customerRepository.existsByPhoneNumberAndIdNot(request.getPhoneNumber(), id)) {
            throw new DuplicatePhoneNumberException(request.getPhoneNumber());
        }

        if (request.getGstNumber() != null && !request.getGstNumber().isBlank()
                && customerRepository.existsByGstNumberAndIdNot(request.getGstNumber(), id)) {
            throw new DuplicateGstNumberException(request.getGstNumber());
        }

        customerMapper.updateEntity(request, customer);

        Customer updated = customerRepository.saveAndFlush(customer);
        return customerMapper.toResponse(updated);
    }

    @Override
    public CustomerResponseDTO deactivateCustomer(Long id) {
        Customer customer = findCustomerById(id);
        customer.setActive(false);
        Customer updated = customerRepository.saveAndFlush(customer);
        return customerMapper.toResponse(updated);
    }

    @Override
    public List<CustomerResponseDTO> searchByName(String name) {
        if (name == null || name.isBlank()) {
            throw new IllegalArgumentException("Search name must not be blank");
        }
        return customerRepository.findByCustomerNameContainingIgnoreCase(name.trim()).stream()
                .map(customerMapper::toResponse)
                .toList();
    }

    @Override
    public CustomerResponseDTO searchByPhone(String phoneNumber) {
        return customerRepository.findByPhoneNumber(phoneNumber)
                .map(customerMapper::toResponse)
                .orElseThrow(() -> ResourceNotFoundException.of(CUSTOMER_RESOURCE, "phoneNumber", phoneNumber));
    }

    @Override
    public List<CustomerResponseDTO> filterByType(CustomerType customerType) {
        return customerRepository.findByCustomerType(customerType).stream()
                .map(customerMapper::toResponse)
                .toList();
    }

    @Override
    public List<CustomerResponseDTO> filterByCity(String city) {
        return customerRepository.findByCityIgnoreCase(city).stream()
                .map(customerMapper::toResponse)
                .toList();
    }

    @Override
    public boolean existsById(Long id) {
        return customerRepository.existsById(id);
    }

    @Override
    public boolean existsByCustomerCode(String customerCode) {
        return customerRepository.existsByCustomerCode(customerCode);
    }

    @Override
    public boolean existsByPhoneNumber(String phoneNumber) {
        return customerRepository.existsByPhoneNumber(phoneNumber);
    }

    @Override
    public CustomerAccountSummaryDTO getAccountSummary(Long id) {
        Customer customer = findCustomerById(id);
        BigDecimal availableCredit = customer.getCreditLimit().subtract(customer.getOutstandingBalance());
        return new CustomerAccountSummaryDTO(
                customer.getId(),
                customer.getCustomerCode(),
                customer.getCustomerName(),
                customer.getCreditLimit(),
                customer.getOutstandingBalance(),
                availableCredit
        );
    }

    private Customer findCustomerById(Long id) {
        return customerRepository.findById(id)
                .orElseThrow(() -> ResourceNotFoundException.of(CUSTOMER_RESOURCE, "id", id));
    }

    private Customer findCustomerByCode(String customerCode) {
        return customerRepository.findByCustomerCode(customerCode)
                .orElseThrow(() -> ResourceNotFoundException.of(CUSTOMER_RESOURCE, "customerCode", customerCode));
    }

    /** Produces the next sequential code, e.g. {@code CUST000001}. Uses a database-safe
     *  strategy: read the max existing sequence and increment, looping until a code is found
     *  that does not already exist. The unique database constraint is the final guarantee. */
    private String generateCustomerCode() {
        long sequence = findTopSequence();
        String candidate = formatCustomerCode(sequence);
        while (customerRepository.existsByCustomerCode(candidate)) {
            sequence++;
            candidate = formatCustomerCode(sequence);
        }
        return candidate;
    }

    private long findTopSequence() {
        return customerRepository.findTopByOrderByIdDesc()
                .map(c -> c.getId() + 1L)
                .orElse(1L);
    }

    private String formatCustomerCode(long sequence) {
        return CUSTOMER_CODE_PREFIX + String.format("%06d", sequence);
    }
}