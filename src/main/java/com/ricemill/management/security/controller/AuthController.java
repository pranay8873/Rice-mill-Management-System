package com.ricemill.management.security.controller;

import com.ricemill.management.common.response.ApiResponse;
import com.ricemill.management.security.entity.User;
import com.ricemill.management.security.service.JwtTokenProvider;
import com.ricemill.management.security.service.LoginRateLimiter;
import com.ricemill.management.security.service.UserPrincipal;
import com.ricemill.management.security.service.RefreshTokenService;
import com.ricemill.management.security.service.RefreshTokenRevocationService;
import com.ricemill.management.security.dto.BootstrapAdminRequest;
import com.ricemill.management.security.service.AuthenticationService;
import com.ricemill.management.security.service.BootstrapAdminService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.*;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.util.Optional;

/**
 * Authentication endpoints.
 *
 * <p>Frontend contract:
 * <ul>
 *   <li>Login: POST /api/v1/auth/login with username and password as form params.
 *       Response contains access token in body and Authorization header; refresh token in
 *       HttpOnly, Secure (prod), SameSite=Strict cookie scoped to /api/v1/auth.</li>
 *   <li>Refresh: POST /api/v1/auth/refresh with no body. Must include the refreshToken cookie
 *       AND the X-XSRF-TOKEN header matching the XSRF-TOKEN cookie (CSRF protection).
 *       Returns new access token and rotated refresh cookie.</li>
 *   <li>Logout: POST /api/v1/auth/logout with the refreshToken cookie and X-XSRF-TOKEN header.
 *       Clears the refresh cookie.</li>
 *   <li>Authenticated requests: Authorization: Bearer &lt;accessToken&gt; header.</li>
 *   <li>Access token lifetime: 15 minutes. Refresh token lifetime: 7 days.</li>
 * </ul>
 */
@RestController
@RequestMapping("/api/v1/auth")
@RequiredArgsConstructor
public class AuthController {

    private final AuthenticationManager authenticationManager;
    private final JwtTokenProvider jwtTokenProvider;
    private final RefreshTokenService refreshTokenService;
    private final RefreshTokenRevocationService refreshTokenRevocationService;
    private final AuthenticationService authenticationService;
    private final BootstrapAdminService bootstrapAdminService;
    private final LoginRateLimiter loginRateLimiter;

    @PostMapping("/bootstrap-admin")
    public ResponseEntity<ApiResponse<String>> bootstrapAdmin(@Valid @RequestBody BootstrapAdminRequest request,
                                                             HttpServletRequest httpRequest) {

        // Rate limiting by IP to prevent brute-force setup key guessing
        String clientIp = httpRequest.getRemoteAddr();
        if (loginRateLimiter.isBlocked("bootstrap:" + clientIp)) {
            int remaining = loginRateLimiter.getRemainingLockoutSeconds("bootstrap:" + clientIp);
            return ResponseEntity.status(HttpStatus.TOO_MANY_REQUESTS)
                    .body(ApiResponse.failure(HttpStatus.TOO_MANY_REQUESTS,
                            "Too many failed bootstrap attempts. Try again in " + remaining + " seconds.", null));
        }

        try {
            bootstrapAdminService.createBootstrapAdmin(
                    request.getSetupKey(),
                    request.getUsername(),
                    request.getPassword(),
                    request.getEmail(),
                    request.getFullName()
            );

            loginRateLimiter.recordSuccess("bootstrap:" + clientIp);
            return ResponseEntity.status(HttpStatus.CREATED)
                    .body(ApiResponse.success(HttpStatus.CREATED, "Bootstrap administrator created successfully", null));
        } catch (IllegalStateException e) {
            // Setup key not configured or admin already exists
            loginRateLimiter.recordFailure("bootstrap:" + clientIp);
            return ResponseEntity.status(HttpStatus.CONFLICT)
                    .body(ApiResponse.failure(HttpStatus.CONFLICT, e.getMessage(), null));
        } catch (SecurityException e) {
            // Invalid setup key
            loginRateLimiter.recordFailure("bootstrap:" + clientIp);
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                    .body(ApiResponse.failure(HttpStatus.UNAUTHORIZED, "Invalid setup key", null));
        } catch (IllegalArgumentException e) {
            // Username or email already exists
            return ResponseEntity.status(HttpStatus.CONFLICT)
                    .body(ApiResponse.failure(HttpStatus.CONFLICT, e.getMessage(), null));
        } catch (org.springframework.dao.DataAccessException e) {
            // Concurrent bootstrap or serialization failure - treat as conflict
            return ResponseEntity.status(HttpStatus.CONFLICT)
                    .body(ApiResponse.failure(HttpStatus.CONFLICT,
                            "Bootstrap could not be completed due to a concurrent request. Try again.", null));
        } catch (Exception e) {
            loginRateLimiter.recordFailure("bootstrap:" + clientIp);
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                    .body(ApiResponse.failure(HttpStatus.INTERNAL_SERVER_ERROR, "Bootstrap failed", null));
        }
    }

    @PostMapping("/login")
    public ResponseEntity<ApiResponse<String>> login(
            @RequestParam String username,
            @RequestParam String password,
            HttpServletRequest request,
            HttpServletResponse response) {

        // Rate limiting: check if account is locked out
        if (loginRateLimiter.isBlocked(username)) {
            int remaining = loginRateLimiter.getRemainingLockoutSeconds(username);
            return ResponseEntity.status(HttpStatus.TOO_MANY_REQUESTS)
                    .body(ApiResponse.failure(HttpStatus.TOO_MANY_REQUESTS,
                            "Too many failed login attempts. Try again in " + remaining + " seconds.", null));
        }

        try {
            Authentication authentication = authenticationManager.authenticate(
                    new UsernamePasswordAuthenticationToken(username, password));

            UserPrincipal userPrincipal = (UserPrincipal) authentication.getPrincipal();
            User user = userPrincipal.getUser();

            String accessToken = jwtTokenProvider.generateAccessToken(user);

            // Set refresh token as HttpOnly, Secure, SameSite cookie
            refreshTokenService.createRefreshToken(user, response);

            // Reset rate limiter on success
            loginRateLimiter.recordSuccess(username);

            return ResponseEntity.ok()
                    .header(HttpHeaders.AUTHORIZATION, "Bearer " + accessToken)
                    .body(ApiResponse.success(HttpStatus.OK, "Login successful", accessToken));
        } catch (Exception e) {
            // Record failure for rate limiting
            loginRateLimiter.recordFailure(username);
            // Consistent error message - do not reveal whether username exists
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                    .body(ApiResponse.failure(HttpStatus.UNAUTHORIZED, "Invalid credentials", null));
        }
    }

    @PostMapping("/refresh")
    public ResponseEntity<ApiResponse<String>> refreshToken(
            HttpServletRequest request,
            HttpServletResponse response) {

        String refreshToken = extractRefreshTokenFromCookie(request);

        if (refreshToken == null) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                    .body(ApiResponse.failure(HttpStatus.UNAUTHORIZED, "Refresh token missing", null));
        }

        // Verify refresh token and get user
        String username = refreshTokenService.getUsernameFromRefreshToken(refreshToken);

        if (username == null) {
            // Reuse detection: the token was not found or is invalid.
            // Check if it is a revoked (but not expired) token indicating reuse.
            // If so, revoke all tokens for the owning user in an independent
            // transaction so the lock held by getUsernameFromRefreshToken is released.
            Long userId = refreshTokenService.getUserIdFromRevokedToken(refreshToken);
            if (userId != null) {
                refreshTokenRevocationService.revokeAllForUserById(userId);
            }
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                    .body(ApiResponse.failure(HttpStatus.UNAUTHORIZED, "Invalid refresh token", null));
        }

        // Ensure user is still active
        User user = authenticationService.getUserDetails(username);
        if (user == null || !user.getIsActive()) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                    .body(ApiResponse.failure(HttpStatus.UNAUTHORIZED, "User account deactivated", null));
        }

        // Check if refresh token is revoked
        if (refreshTokenService.isRevoked(refreshToken)) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                    .body(ApiResponse.failure(HttpStatus.UNAUTHORIZED, "Refresh token revoked", null));
        }

        // Check expiry
        if (!refreshTokenService.isValid(refreshToken)) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                    .body(ApiResponse.failure(HttpStatus.UNAUTHORIZED, "Refresh token expired", null));
        }

        // Rotate refresh token - invalidate old, issue new one
        try {
            refreshTokenService.rotateRefreshToken(refreshToken, response);
        } catch (UsernameNotFoundException e) {
            // Concurrent reuse: the token was revoked between the initial check and
            // the lock acquisition. Trigger reuse detection revocation.
            Long userId = refreshTokenService.getUserIdFromRevokedToken(refreshToken);
            if (userId != null) {
                refreshTokenRevocationService.revokeAllForUserById(userId);
            }
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                    .body(ApiResponse.failure(HttpStatus.UNAUTHORIZED, "Invalid refresh token", null));
        }

        String newAccessToken = jwtTokenProvider.generateAccessToken(user);

        return ResponseEntity.ok()
                .header("Authorization", "Bearer " + newAccessToken)
                .body(ApiResponse.success(HttpStatus.OK, "Token refreshed", newAccessToken));
    }

    @PostMapping("/logout")
    public ResponseEntity<ApiResponse<Void>> logout(
            HttpServletRequest request,
            HttpServletResponse response) {

        String refreshToken = extractRefreshTokenFromCookie(request);

        if (refreshToken != null) {
            refreshTokenService.revokeRefreshToken(refreshToken);
        }

        // Clear refresh token cookie
        refreshTokenService.clearRefreshTokenCookie(response);

        return ResponseEntity.ok()
                .body(ApiResponse.success(HttpStatus.OK, "Logged out successfully", null));
    }

    @GetMapping("/me")
    public ResponseEntity<ApiResponse<User>> getCurrentUser(org.springframework.security.core.Authentication authentication) {
        if (authentication == null || !authentication.isAuthenticated()) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                    .body(ApiResponse.failure(HttpStatus.UNAUTHORIZED, "Not authenticated", null));
        }
        UserPrincipal principal = (UserPrincipal) authentication.getPrincipal();
        User user = principal.getUser();
        return ResponseEntity.ok(ApiResponse.success(HttpStatus.OK, "User profile retrieved", user));
    }

    @PostMapping("/change-password")
    public ResponseEntity<ApiResponse<Void>> changePassword(
            org.springframework.security.core.Authentication authentication,
            @RequestParam String currentPassword,
            @RequestParam String newPassword) {

        if (authentication == null || !authentication.isAuthenticated()) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                    .body(ApiResponse.failure(HttpStatus.UNAUTHORIZED, "Not authenticated", null));
        }
        UserPrincipal principal = (UserPrincipal) authentication.getPrincipal();
        try {
            authenticationService.changePassword(principal.getUsername(), currentPassword, newPassword);
        } catch (org.springframework.security.authentication.BadCredentialsException ex) {
            return ResponseEntity.status(HttpStatus.BAD_REQUEST)
                    .body(ApiResponse.failure(HttpStatus.BAD_REQUEST, ex.getMessage(), null));
        }

        return ResponseEntity.ok()
                .body(ApiResponse.success(HttpStatus.OK, "Password changed successfully", null));
    }

    private String extractRefreshTokenFromCookie(HttpServletRequest request) {
        String cookieHeader = request.getHeader("Cookie");
        if (cookieHeader == null) {
            return null;
        }
        String[] cookies = cookieHeader.split(";");
        for (String cookie : cookies) {
            cookie = cookie.trim();
            if (cookie.startsWith("refreshToken=")) {
                return cookie.substring("refreshToken=".length());
            }
        }
        return null;
    }
}