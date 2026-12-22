package com.ricemill.management.customer.mapper;

import com.ricemill.management.customer.dto.request.CustomerRequestDTO;
import com.ricemill.management.customer.dto.request.CustomerUpdateDTO;
import com.ricemill.management.customer.dto.response.CustomerResponseDTO;
import com.ricemill.management.customer.entity.Customer;
import org.springframework.stereotype.Component;

@Component
public class CustomerMapper {

    public Customer toEntity(CustomerRequestDTO request) {
        Customer customer = new Customer();
        customer.setCustomerName(trimToNull(request.getCustomerName()));
        customer.setCustomerType(request.getCustomerType());
        customer.setPhoneNumber(trimToNull(request.getPhoneNumber()));
        customer.setAlternatePhoneNumber(trimToNull(request.getAlternatePhoneNumber()));
        customer.setEmail(trimToNull(request.getEmail()));
        customer.setAddress(trimToNull(request.getAddress()));
        customer.setCity(trimToNull(request.getCity()));
        customer.setState(trimToNull(request.getState()));
        customer.setPincode(trimToNull(request.getPincode()));
        customer.setGstNumber(trimToNull(request.getGstNumber()));
        customer.setNotes(trimToNull(request.getNotes()));
        customer.setActive(true);
        customer.setCreditLimit(request.getCreditLimit() != null ? request.getCreditLimit() : java.math.BigDecimal.ZERO);
        customer.setOutstandingBalance(java.math.BigDecimal.ZERO);
        return customer;
    }

    public CustomerResponseDTO toResponse(Customer customer) {
        CustomerResponseDTO dto = new CustomerResponseDTO();
        dto.setId(customer.getId());
        dto.setCustomerCode(customer.getCustomerCode());
        dto.setCustomerName(customer.getCustomerName());
        dto.setCustomerType(customer.getCustomerType());
        dto.setPhoneNumber(customer.getPhoneNumber());
        dto.setAlternatePhoneNumber(customer.getAlternatePhoneNumber());
        dto.setEmail(customer.getEmail());
        dto.setAddress(customer.getAddress());
        dto.setCity(customer.getCity());
        dto.setState(customer.getState());
        dto.setPincode(customer.getPincode());
        dto.setGstNumber(customer.getGstNumber());
        dto.setCreditLimit(customer.getCreditLimit());
        dto.setOutstandingBalance(customer.getOutstandingBalance());
        dto.setActive(customer.getActive());
        dto.setCreatedAt(customer.getCreatedAt());
        dto.setUpdatedAt(customer.getUpdatedAt());
        dto.setNotes(customer.getNotes());
        return dto;
    }

    /** Copies only the editable request fields onto an existing entity. */
    public void updateEntity(CustomerRequestDTO request, Customer customer) {
        customer.setCustomerName(trimToNull(request.getCustomerName()));
        customer.setCustomerType(request.getCustomerType());
        customer.setPhoneNumber(trimToNull(request.getPhoneNumber()));
        customer.setAlternatePhoneNumber(trimToNull(request.getAlternatePhoneNumber()));
        customer.setEmail(trimToNull(request.getEmail()));
        customer.setAddress(trimToNull(request.getAddress()));
        customer.setCity(trimToNull(request.getCity()));
        customer.setState(trimToNull(request.getState()));
        customer.setPincode(trimToNull(request.getPincode()));
        customer.setGstNumber(trimToNull(request.getGstNumber()));
        customer.setNotes(trimToNull(request.getNotes()));
        customer.setCreditLimit(request.getCreditLimit() != null ? request.getCreditLimit() : customer.getCreditLimit());
        // outstandingBalance, active, id, customerCode, timestamps remain untouched
    }

    public void updateEntity(CustomerUpdateDTO request, Customer customer) {
        customer.setCustomerName(trimToNull(request.getCustomerName()));
        customer.setCustomerType(request.getCustomerType());
        customer.setPhoneNumber(trimToNull(request.getPhoneNumber()));
        customer.setAlternatePhoneNumber(trimToNull(request.getAlternatePhoneNumber()));
        customer.setEmail(trimToNull(request.getEmail()));
        customer.setAddress(trimToNull(request.getAddress()));
        customer.setCity(trimToNull(request.getCity()));
        customer.setState(trimToNull(request.getState()));
        customer.setPincode(trimToNull(request.getPincode()));
        customer.setGstNumber(trimToNull(request.getGstNumber()));
        customer.setNotes(trimToNull(request.getNotes()));
        // id, customerCode, createdAt, updatedAt remain untouched; outstandingBalance and creditLimit may be updated
    }

    private String trimToNull(String value) {
        if (value == null) {
            return null;
        }
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }
}