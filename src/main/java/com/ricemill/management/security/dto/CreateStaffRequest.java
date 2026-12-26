package com.ricemill.management.security.dto;

import com.ricemill.management.security.enums.RoleName;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.Setter;

/**
 * ADMIN-only payload for provisioning a new staff login account.
 *
 * <p>Allowed staff roles are validated server-side as {@code MANAGER}, {@code ACCOUNTANT}, or
 * {@code OPERATOR}. {@code ADMIN} is rejected.
 */
@Getter
@Setter
public class CreateStaffRequest {

    @NotBlank(message = "Full name is required")
    @Size(min = 2, max = 100, message = "Full name must be between 2 and 100 characters")
    private String fullName;

    @NotBlank(message = "Username is required")
    @Size(min = 3, max = 50, message = "Username must be between 3 and 50 characters")
    @Pattern(
            regexp = "^[A-Za-z0-9._-]+$",
            message = "Username may only contain letters, numbers, dots, underscores, and hyphens"
    )
    private String username;

    @NotBlank(message = "Email is required")
    @Email(message = "Please enter a valid email address")
    @Size(max = 100, message = "Email must not exceed 100 characters")
    private String email;

    @NotBlank(message = "Phone number is required")
    @Pattern(
            regexp = "^\\+?[0-9][0-9\\s-]{6,18}[0-9]$",
            message = "Please enter a valid phone number (8 to 20 digits, optional leading +)"
    )
    @Size(max = 20, message = "Phone number must not exceed 20 characters")
    private String phoneNumber;

    @NotNull(message = "Staff role is required")
    private RoleName role;

    @NotBlank(message = "Initial temporary password is required")
    @Size(min = 8, max = 128, message = "Temporary password must be between 8 and 128 characters")
    private String temporaryPassword;
}
