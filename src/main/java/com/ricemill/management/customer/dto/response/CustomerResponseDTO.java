package com.ricemill.management.customer.dto.response;

import com.ricemill.management.customer.enums.CustomerType;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDateTime;
import java.math.BigDecimal;

/**
 * Outbound representation of a customer. The JPA entity is never serialized directly,
 * which keeps the database model decoupled from the public API contract.
 */
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class CustomerResponseDTO {

    private Long id;
    private String customerCode;
    private String customerName;
    private CustomerType customerType;
    private String phoneNumber;
    private String alternatePhoneNumber;
    private String email;
    private String address;
    private String city;
    private String state;
    private String pincode;
    private String gstNumber;
    private BigDecimal creditLimit;
    private BigDecimal outstandingBalance;
    private Boolean active;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
    private String notes;
}