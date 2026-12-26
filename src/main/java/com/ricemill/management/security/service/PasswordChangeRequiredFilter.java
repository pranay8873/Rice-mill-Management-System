package com.ricemill.management.security.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.ricemill.management.common.response.ApiResponse;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.util.Set;

/**
 * Enforces mandatory first-login / post-reset password changes on the backend.
 *
 * <p>When an authenticated user has {@code mustChangePassword == true}, every endpoint is
 * rejected with HTTP 403 Forbidden except the minimal endpoints required to read profile status,
 * change their password, refresh/logout, or submit a public farmer registration.
 */
public class PasswordChangeRequiredFilter extends OncePerRequestFilter {

    private static final Set<String> ALLOWED_PATHS = Set.of(
            "/api/v1/auth/me",
            "/api/v1/auth/change-password",
            "/api/v1/auth/refresh",
            "/api/v1/auth/logout",
            "/api/v1/public/farmers/register"
    );

    private final ObjectMapper objectMapper = new ObjectMapper().findAndRegisterModules();

    @Override
    protected void doFilterInternal(HttpServletRequest request,
                                    HttpServletResponse response,
                                    FilterChain filterChain)
            throws ServletException, IOException {

        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth != null && auth.isAuthenticated() && auth.getPrincipal() instanceof UserPrincipal principal) {
            boolean mustChange = Boolean.TRUE.equals(principal.getUser().getMustChangePassword());
            String path = request.getRequestURI();

            if (mustChange && !ALLOWED_PATHS.contains(path)) {
                response.setStatus(HttpStatus.FORBIDDEN.value());
                response.setContentType(MediaType.APPLICATION_JSON_VALUE);
                ApiResponse<Void> body = ApiResponse.failure(
                        HttpStatus.FORBIDDEN,
                        "Password change required before accessing this resource",
                        null
                );
                objectMapper.writeValue(response.getOutputStream(), body);
                return;
            }
        }

        filterChain.doFilter(request, response);
    }
}
