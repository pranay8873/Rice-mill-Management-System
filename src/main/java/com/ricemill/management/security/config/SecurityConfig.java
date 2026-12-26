package com.ricemill.management.security.config;

import com.ricemill.management.security.service.JwtAuthenticationFilter;
import com.ricemill.management.security.service.JwtTokenProvider;
import com.ricemill.management.security.service.UserDetailsServiceImpl;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.AuthenticationProvider;
import org.springframework.security.authentication.dao.DaoAuthenticationProvider;
import org.springframework.security.config.annotation.authentication.configuration.AuthenticationConfiguration;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.CorsConfigurationSource;
import org.springframework.web.cors.UrlBasedCorsConfigurationSource;

import java.util.List;

@Configuration
@EnableWebSecurity
@EnableMethodSecurity(prePostEnabled = true)
public class SecurityConfig {

    private final UserDetailsServiceImpl userDetailsService;

    @org.springframework.beans.factory.annotation.Value("${app.security.cors.allowed-origins:}")
    private String allowedOriginsProperty;

    public SecurityConfig(UserDetailsServiceImpl userDetailsService) {
        this.userDetailsService = userDetailsService;
    }

    @Bean
    public JwtTokenProvider jwtTokenProvider(
            @Value("${app.security.jwt.secret}") String secret,
            @Value("${app.security.jwt.access-token-validity-minutes:15}") int accessTokenValidityMinutes,
            @Value("${app.security.jwt.refresh-token-validity-days:7}") int refreshTokenValidityDays) {
        return new JwtTokenProvider(secret, accessTokenValidityMinutes, refreshTokenValidityDays);
    }

    @Bean
    public JwtAuthenticationFilter jwtAuthenticationFilter(JwtTokenProvider jwtTokenProvider) {
        return new JwtAuthenticationFilter(jwtTokenProvider, userDetailsService);
    }

    @Bean
    public SecurityFilterChain securityFilterChain(HttpSecurity http, JwtAuthenticationFilter jwtAuthenticationFilter) throws Exception {
        http
            .csrf(csrf -> csrf
                .csrfTokenRepository(org.springframework.security.web.csrf.CookieCsrfTokenRepository.withHttpOnlyFalse())
                .csrfTokenRequestHandler(new org.springframework.security.web.csrf.CsrfTokenRequestAttributeHandler())
                .requireCsrfProtectionMatcher(request -> {
                    String path = request.getRequestURI();
                    // CSRF protection only for cookie-based refresh/logout operations
                    return path.equals("/api/v1/auth/refresh") || path.equals("/api/v1/auth/logout");
                })
            )
            .cors(cors -> cors.configurationSource(corsConfigurationSource()))
            .sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
            .exceptionHandling(ex -> ex
                .authenticationEntryPoint(new org.springframework.security.web.authentication.HttpStatusEntryPoint(org.springframework.http.HttpStatus.UNAUTHORIZED))
            )
            .authorizeHttpRequests(auth -> auth
                // Public endpoints
                .requestMatchers(
                        "/api/v1/auth/login",
                        "/api/v1/auth/refresh",
                        "/api/v1/auth/logout",
                        "/api/v1/auth/bootstrap-admin",
                        "/api/v1/auth/farmer/request-otp",
                        "/api/v1/auth/farmer/verify-otp"
                ).permitAll()
                // Public farmer registration only (POST creates a Farmer record; never a User login)
                .requestMatchers(org.springframework.http.HttpMethod.POST, "/api/v1/public/farmers/register").permitAll()
                // Farmer portal - FARMER role only (ownership enforced server-side)
                .requestMatchers("/api/v1/farmer-portal/**").hasRole("FARMER")
                // User management - ADMIN only
                .requestMatchers("/api/v1/users/**").hasRole("ADMIN")
                // Staff business modules - explicitly exclude FARMER role
                .requestMatchers(
                        "/api/v1/dashboard/**",
                        "/api/v1/farmers/**",
                        "/api/v1/procurements/**",
                        "/api/v1/milling-batches/**",
                        "/api/v1/inventory/**",
                        "/api/v1/customers/**",
                        "/api/v1/sales/**",
                        "/api/v1/accounting/**",
                        "/api/v1/reports/**"
                ).hasAnyRole("ADMIN", "MANAGER", "ACCOUNTANT", "OPERATOR")
                // All other endpoints require authentication
                .anyRequest().authenticated()
            )
            .authenticationProvider(authenticationProvider())
            .addFilterBefore(jwtAuthenticationFilter, UsernamePasswordAuthenticationFilter.class)
            .addFilterAfter(new com.ricemill.management.security.service.PasswordChangeRequiredFilter(), JwtAuthenticationFilter.class);

        return http.build();
    }

    @Bean
    public AuthenticationProvider authenticationProvider() {
        DaoAuthenticationProvider provider = new DaoAuthenticationProvider(userDetailsService);
        provider.setPasswordEncoder(passwordEncoder());
        return provider;
    }

    @Bean
    public PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder(12);
    }

    @Bean
    public AuthenticationManager authenticationManager(AuthenticationConfiguration config) throws Exception {
        return config.getAuthenticationManager();
    }

    @Bean
    public CorsConfigurationSource corsConfigurationSource() {
        CorsConfiguration configuration = new CorsConfiguration();
        java.util.List<String> origins = new java.util.ArrayList<>();
        if (allowedOriginsProperty != null && !allowedOriginsProperty.isBlank()) {
            for (String o : allowedOriginsProperty.split(",")) {
                String trimmed = o.trim();
                if (!trimmed.isEmpty()) {
                    origins.add(trimmed);
                }
            }
        }
        configuration.setAllowedOrigins(origins);
        configuration.setAllowedMethods(List.of("GET", "POST", "PUT", "PATCH", "DELETE", "OPTIONS"));
        configuration.setAllowedHeaders(List.of("*"));
        configuration.setAllowCredentials(true);
        configuration.setMaxAge(3600L);

        UrlBasedCorsConfigurationSource source = new UrlBasedCorsConfigurationSource();
        source.registerCorsConfiguration("/**", configuration);
        return source;
    }
}