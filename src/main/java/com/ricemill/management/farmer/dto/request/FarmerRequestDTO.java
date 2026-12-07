package com.ricemill.management.farmer.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/**
 * Input payload for registering or updating a farmer.
 *
 * <p>Deliberately has no {@code id}, {@code farmerCode}, timestamps or {@code active} field:
 * those values are owned by the server and can never be changed by a client.</p>
 */
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class FarmerRequestDTO {

    @NotBlank(message = "Full name is required")
    @Size(min = 2, max = 100, message = "Full name must be between 2 and 100 characters")
    private String fullName;

    @NotBlank(message = "Phone number is required")
    @Pattern(regexp = "^[6-9]\\d{9}$",
            message = "Phone number must be a valid 10-digit Indian mobile number")
    private String phoneNumber;

    @Pattern(regexp = "^$|^[6-9]\\d{9}$",
            message = "Alternate phone number must be a valid 10-digit Indian mobile number")
    private String alternatePhoneNumber;

    @Size(max = 100, message = "Village must not exceed 100 characters")
    private String village;

    @Size(max = 100, message = "Mandal must not exceed 100 characters")
    private String mandal;

    @Size(max = 100, message = "District must not exceed 100 characters")
    private String district;

    @Size(max = 100, message = "State must not exceed 100 characters")
    private String state;

    @Pattern(regexp = "^$|^[1-9]\\d{5}$", message = "PIN code must be a valid 6-digit PIN code")
    private String pinCode;
}
