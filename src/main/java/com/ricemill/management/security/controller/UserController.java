package com.ricemill.management.security.controller;

import com.ricemill.management.common.response.ApiResponse;
import com.ricemill.management.security.entity.User;
import com.ricemill.management.security.enums.RoleName;
import com.ricemill.management.security.service.UserService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

@RestController
@RequestMapping("/api/v1/users")
@RequiredArgsConstructor
@PreAuthorize("hasRole('ADMIN')")
public class UserController {

    private final UserService userService;

    @PostMapping
    public ResponseEntity<ApiResponse<User>> createUser(
            @RequestParam String username,
            @RequestParam String email,
            @RequestParam String password,
            @RequestParam(required = false) String fullName,
            @RequestParam(required = false) Set<String> roles) {

        Set<RoleName> roleNames = roles == null ? Set.of(RoleName.OPERATOR) :
                roles.stream().map(RoleName::valueOf).collect(Collectors.toSet());

        User user = userService.createUser(username, email, password, fullName, roleNames);

        // Don't expose password hash
        user.setPasswordHash(null);

        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.success(HttpStatus.CREATED, "User created successfully", user));
    }

    @GetMapping
    public ResponseEntity<ApiResponse<List<User>>> getAllUsers() {
        List<User> users = userService.getAllUsers();
        // Don't expose password hashes
        users.forEach(u -> u.setPasswordHash(null));
        return ResponseEntity.ok(ApiResponse.success(HttpStatus.OK, "Users retrieved successfully", users));
    }

    @GetMapping("/{id}")
    public ResponseEntity<ApiResponse<User>> getUserById(@PathVariable Long id) {
        User user = userService.getUserById(id);
        user.setPasswordHash(null);
        return ResponseEntity.ok(ApiResponse.success(HttpStatus.OK, "User retrieved successfully", user));
    }

    @PutMapping("/{id}")
    public ResponseEntity<ApiResponse<User>> updateUser(
            @PathVariable Long id,
            @RequestParam(required = false) String email,
            @RequestParam(required = false) String fullName) {

        User user = userService.updateUser(id, email, fullName);
        user.setPasswordHash(null);
        return ResponseEntity.ok(ApiResponse.success(HttpStatus.OK, "User updated successfully", user));
    }

    @PatchMapping("/{id}/deactivate")
    public ResponseEntity<ApiResponse<User>> deactivateUser(
            @PathVariable Long id,
            org.springframework.security.core.Authentication authentication) {
        String currentUsername = authentication != null ? authentication.getName() : null;
        User user = userService.deactivateUser(id, currentUsername);
        user.setPasswordHash(null);
        return ResponseEntity.ok(ApiResponse.success(HttpStatus.OK, "User deactivated successfully", user));
    }

    @PatchMapping("/{id}/role")
    public ResponseEntity<ApiResponse<User>> assignRole(
            @PathVariable Long id,
            @RequestParam Set<String> roles,
            org.springframework.security.core.Authentication authentication) {

        Set<RoleName> roleNames = roles.stream().map(RoleName::valueOf).collect(Collectors.toSet());
        String currentUsername = authentication != null ? authentication.getName() : null;
        User user = userService.assignRole(id, roleNames, currentUsername);
        user.setPasswordHash(null);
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