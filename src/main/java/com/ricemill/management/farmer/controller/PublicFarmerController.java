package com.ricemill.management.farmer.controller;

import com.ricemill.management.common.response.ApiResponse;
import com.ricemill.management.farmer.dto.request.FarmerRequestDTO;
import com.ricemill.management.farmer.dto.response.FarmerResponseDTO;
import com.ricemill.management.farmer.dto.response.PublicFarmerRegistrationResponse;
import com.ricemill.management.farmer.service.FarmerService;
import com.ricemill.management.security.service.LoginRateLimiter;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Public self-registration endpoint for farmers.
 *
 * <p>Creates ONLY a {@code Farmer} business record. It never creates a {@code User} login account
 * and never exposes farmer IDs, timestamps, listings, searches, updates, or other farmer records.
 */
@RestController
@RequestMapping("/api/v1/public/farmers")
@RequiredArgsConstructor
public class PublicFarmerController {

    private final FarmerService farmerService;
    private final LoginRateLimiter loginRateLimiter;

    @PostMapping("/register")
    public ResponseEntity<ApiResponse<PublicFarmerRegistrationResponse>> registerFarmerPublic(
            @Valid @RequestBody FarmerRequestDTO request,
            HttpServletRequest httpRequest) {

        String rateKey = "public-farmer:" + httpRequest.getRemoteAddr();
        if (loginRateLimiter.isBlocked(rateKey)) {
            int remaining = loginRateLimiter.getRemainingLockoutSeconds(rateKey);
            return ResponseEntity.status(HttpStatus.TOO_MANY_REQUESTS)
                    .body(ApiResponse.failure(
                            HttpStatus.TOO_MANY_REQUESTS,
                            "Too many registration attempts. Please try again in " + remaining + " seconds.",
                            null
                    ));
        }

        FarmerResponseDTO saved = farmerService.registerFarmer(request);
        PublicFarmerRegistrationResponse confirmation = new PublicFarmerRegistrationResponse(
                saved.getFarmerCode(),
                "Your farmer profile has been registered successfully."
        );

        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.success(
                        HttpStatus.CREATED,
                        "Farmer registered successfully",
                        confirmation
                ));
    }
}
