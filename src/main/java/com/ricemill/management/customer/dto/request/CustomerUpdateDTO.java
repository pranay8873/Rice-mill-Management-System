package com.ricemill.management.customer.dto.request;

import com.ricemill.management.customer.enums.CustomerType;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.math.BigDecimal;

/**
 * Input payload for updating a customer.
 *
 * <p>Only fields present in the request are updated; server-owned values
 * (id, customerCode, timestamps, isActive, outstandingBalance) are never modified.</p>
 */
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class CustomerUpdateDTO {

    @NotBlank(message = "Customer name must not be blank")
    @Size(min = 2, max = 100, message = "Customer name must be between 2 and 100 characters")
    private String customerName;

    @NotNull(message = "Customer type must not be null")
    private CustomerType customerType;

    @NotBlank(message = "Phone number must not be blank")
    @Pattern(regexp = "^[0-9+\\- ]{7,15}$",
            message = "Phone number must be a valid phone number")
    private String phoneNumber;

    @Pattern(regexp = "^$|^[0-9+\\- ]{7,15}$",
            message = "Alternate phone number must be a valid phone number")
    private String alternatePhoneNumber;

    @Email(message = "Email must be a valid email address")
    @Size(max = 100, message = "Email must not exceed 100 characters")
    private String email;

    @Size(max = 200, message = "Address must not exceed 200 characters")
    private String address;

    @Size(max = 50, message = "City must not exceed 50 characters")
    private String city;

    @Size(max = 50, message = "State must not exceed 50 characters")
    private String state;

    @Pattern(regexp = "^$|^[1-9][0-9]{5}$",
            message = "Pincode must be a valid 6-digit pincode")
    private String pincode;

    @Pattern(regexp = "^$|^[0-9]{2}[A-Z]{5}[0-9]{4}[A-Z]{1}[1-9A-Z]{1}Z[0-9A-Z]{1}$",
            message = "GST number must follow the appropriate format")
    private String gstNumber;

    @DecimalMin(value = "0.0", inclusive = true, message = "Credit limit must be non-negative")
    private BigDecimal creditLimit;

    @Size(max = 500, message = "Notes must not exceed 500 characters")
    private String notes;
}