package com.ricemill.management.farmer.dto.response;

import lombok.AllArgsConstructor;
import lombok.Getter;

/**
 * Minimal response returned by public farmer registration.
 * Deliberately exposes only the generated farmer code and confirmation text.
 */
@Getter
@AllArgsConstructor
public class PublicFarmerRegistrationResponse {
    private final String farmerCode;
    private final String message;
}
