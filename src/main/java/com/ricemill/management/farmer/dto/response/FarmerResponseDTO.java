package com.ricemill.management.farmer.dto.response;

import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDateTime;

/**
 * Outbound representation of a farmer. The JPA entity is never serialized directly, which keeps
 * the database model decoupled from the public API contract.
 */
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class FarmerResponseDTO {

    private Long id;
    private String farmerCode;
    private String fullName;
    private String phoneNumber;
    private String alternatePhoneNumber;
    private String village;
    private String mandal;
    private String district;
    private String state;
    private String pinCode;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
    private Boolean active;
}
