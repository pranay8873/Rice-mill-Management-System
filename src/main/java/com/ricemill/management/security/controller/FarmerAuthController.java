package com.ricemill.management.security.controller;

import com.ricemill.management.common.response.ApiResponse;
import com.ricemill.management.security.otp.HttpOtpDeliveryService.OtpDeliveryException;
import com.ricemill.management.security.otp.OtpDeliveryNotConfiguredException;
import com.ricemill.management.security.service.FarmerOtpAuthService;
import com.ricemill.management.security.service.FarmerOtpAuthService.InvalidOtpException;
import com.ricemill.management.security.service.FarmerOtpAuthService.RateLimitExceededException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import lombok.Getter;
import lombok.RequiredArgsConstructor;
import lombok.Setter;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

/**
 * Passwordless OTP authentication endpoints exclusively for registered farmers.
 * Reuses the existing JWT access-token and HttpOnly refresh-token cookie architecture.
 */
@RestController
@RequestMapping("/api/v1/auth/farmer")
@RequiredArgsConstructor
public class FarmerAuthController {

    private final FarmerOtpAuthService farmerOtpAuthService;

    @PostMapping("/request-otp")
    public ResponseEntity<ApiResponse<Map<String, Object>>> requestOtp(
            @Valid @RequestBody RequestOtpPayload payload,
            HttpServletRequest httpRequest) {
        try {
            Map<String, Object> result = farmerOtpAuthService.requestOtp(
                    payload.getPhoneNumber(),
                    httpRequest.getRemoteAddr()
            );
            return ResponseEntity.ok(ApiResponse.success(
                    HttpStatus.OK,
                    String.valueOf(result.get("message")),
                    result
            ));
        } catch (RateLimitExceededException ex) {
            return ResponseEntity.status(HttpStatus.TOO_MANY_REQUESTS)
                    .body(ApiResponse.failure(HttpStatus.TOO_MANY_REQUESTS, ex.getMessage(), null));
        } catch (OtpDeliveryNotConfiguredException ex) {
            return ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE)
                    .body(ApiResponse.failure(HttpStatus.SERVICE_UNAVAILABLE, ex.getMessage(), null));
        } catch (OtpDeliveryException ex) {
            return ResponseEntity.status(HttpStatus.BAD_GATEWAY)
                    .body(ApiResponse.failure(HttpStatus.BAD_GATEWAY, ex.getMessage(), null));
        }
    }

    @PostMapping("/verify-otp")
    public ResponseEntity<ApiResponse<String>> verifyOtp(
            @Valid @RequestBody VerifyOtpPayload payload,
            HttpServletRequest httpRequest,
            HttpServletResponse httpResponse) {
        try {
            String accessToken = farmerOtpAuthService.verifyOtp(
                    payload.getPhoneNumber(),
                    payload.getOtp(),
                    httpRequest.getRemoteAddr(),
                    httpResponse
            );
            return ResponseEntity.ok()
                    .header(HttpHeaders.AUTHORIZATION, "Bearer " + accessToken)
                    .body(ApiResponse.success(HttpStatus.OK, "Login successful", accessToken));
        } catch (RateLimitExceededException ex) {
            return ResponseEntity.status(HttpStatus.TOO_MANY_REQUESTS)
                    .body(ApiResponse.failure(HttpStatus.TOO_MANY_REQUESTS, ex.getMessage(), null));
        } catch (InvalidOtpException ex) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                    .body(ApiResponse.failure(HttpStatus.UNAUTHORIZED, ex.getMessage(), null));
        }
    }

    @Getter
    @Setter
    public static class RequestOtpPayload {
        @NotBlank(message = "Mobile number is required")
        @Pattern(
                regexp = "^[6-9]\\d{9}$",
                message = "Enter a valid 10-digit Indian mobile number starting with 6–9"
        )
        private String phoneNumber;
    }

    @Getter
    @Setter
    public static class VerifyOtpPayload {
        @NotBlank(message = "Mobile number is required")
        @Pattern(
                regexp = "^[6-9]\\d{9}$",
                message = "Enter a valid 10-digit Indian mobile number starting with 6–9"
        )
        private String phoneNumber;

        @NotBlank(message = "OTP is required")
        @Pattern(regexp = "^\\d{6}$", message = "OTP must be a 6-digit number")
        private String otp;
    }
}
