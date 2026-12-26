package com.ricemill.management.security.controller;

import com.ricemill.management.common.response.ApiResponse;
import com.ricemill.management.security.dto.CreateStaffRequest;
import com.ricemill.management.security.entity.User;
import com.ricemill.management.security.enums.RoleName;
import com.ricemill.management.security.service.UserService;
import com.ricemill.management.security.service.UserService.DuplicateUserFieldException;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

@RestController
@RequestMapping("/api/v1/users")
@RequiredArgsConstructor
@PreAuthorize("hasRole('ADMIN')")
public class UserController {

    private final UserService userService;

    @PostMapping
    public ResponseEntity<ApiResponse<User>> createStaffUser(
            @Valid @RequestBody CreateStaffRequest request) {

        try {
            User user = userService.createStaffUser(request);

            return ResponseEntity.status(HttpStatus.CREATED)
                    .body(ApiResponse.success(HttpStatus.CREATED, "Staff account created successfully", user));
        } catch (DuplicateUserFieldException ex) {
            return ResponseEntity.status(HttpStatus.CONFLICT)
                    .body(ApiResponse.failure(
                            HttpStatus.CONFLICT,
                            ex.getMessage(),
                            Map.of(ex.getField(), ex.getMessage())
                    ));
        }
    }

    @GetMapping
    public ResponseEntity<ApiResponse<List<User>>> getAllUsers() {
        List<User> users = userService.getAllUsers();
        return ResponseEntity.ok(ApiResponse.success(HttpStatus.OK, "Users retrieved successfully", users));
    }

    @GetMapping("/{id}")
    public ResponseEntity<ApiResponse<User>> getUserById(@PathVariable Long id) {
        User user = userService.getUserById(id);
        return ResponseEntity.ok(ApiResponse.success(HttpStatus.OK, "User retrieved successfully", user));
    }

    @PutMapping("/{id}")
    public ResponseEntity<ApiResponse<User>> updateUser(
            @PathVariable Long id,
            @RequestParam(required = false) String email,
            @RequestParam(required = false) String fullName) {

        User user = userService.updateUser(id, email, fullName);
        return ResponseEntity.ok(ApiResponse.success(HttpStatus.OK, "User updated successfully", user));
    }

    @PatchMapping("/{id}/deactivate")
    public ResponseEntity<ApiResponse<User>> deactivateUser(
            @PathVariable Long id,
            org.springframework.security.core.Authentication authentication) {
        String currentUsername = authentication != null ? authentication.getName() : null;
        User user = userService.deactivateUser(id, currentUsername);
        return ResponseEntity.ok(ApiResponse.success(HttpStatus.OK, "User deactivated successfully", user));
    }

    @PatchMapping("/{id}/activate")
    public ResponseEntity<ApiResponse<User>> activateUser(@PathVariable Long id) {
        try {
            User user = userService.activateUser(id);
            return ResponseEntity.ok(ApiResponse.success(HttpStatus.OK, "User reactivated successfully", user));
        } catch (IllegalStateException ex) {
            return ResponseEntity.status(HttpStatus.CONFLICT)
                    .body(ApiResponse.failure(HttpStatus.CONFLICT, ex.getMessage(), null));
        }
    }

    @PatchMapping("/{id}/role")
    public ResponseEntity<ApiResponse<User>> assignRole(
            @PathVariable Long id,
            @RequestParam Set<String> roles,
            org.springframework.security.core.Authentication authentication) {

        Set<RoleName> roleNames = roles.stream().map(RoleName::valueOf).collect(Collectors.toSet());
        if (roleNames.isEmpty() || !UserService.ALLOWED_STAFF_ROLES.containsAll(roleNames)) {
            return ResponseEntity.status(HttpStatus.BAD_REQUEST)
                    .body(ApiResponse.failure(
                            HttpStatus.BAD_REQUEST,
                            "Only staff roles (MANAGER, ACCOUNTANT, OPERATOR) may be assigned through staff management.",
                            null
                    ));
        }
        String currentUsername = authentication != null ? authentication.getName() : null;
        User user = userService.assignRole(id, roleNames, currentUsername);
        return ResponseEntity.ok(ApiResponse.success(HttpStatus.OK, "Roles assigned successfully", user));
    }

    @PatchMapping("/{id}/reset-password")
    public ResponseEntity<ApiResponse<Void>> resetPassword(
            @PathVariable Long id,
            @RequestParam String newPassword) {

        userService.resetPassword(id, newPassword);
        return ResponseEntity.ok(ApiResponse.success(HttpStatus.OK, "Password reset successfully", null));
    }
}