package com.ricemill.management.security.service;

import com.ricemill.management.security.entity.Role;
import com.ricemill.management.security.entity.User;
import com.ricemill.management.security.enums.RoleName;
import com.ricemill.management.security.repository.RoleRepository;
import com.ricemill.management.security.repository.RefreshTokenRepository;
import com.ricemill.management.security.repository.UserRepository;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

@Service
public class UserService {

    private final UserRepository userRepository;
    private final RoleRepository roleRepository;
    private final PasswordEncoder passwordEncoder;
    private final RefreshTokenRepository refreshTokenRepository;

    public UserService(UserRepository userRepository, RoleRepository roleRepository, PasswordEncoder passwordEncoder, RefreshTokenRepository refreshTokenRepository) {
        this.userRepository = userRepository;
        this.roleRepository = roleRepository;
        this.passwordEncoder = passwordEncoder;
        this.refreshTokenRepository = refreshTokenRepository;
    }

    @Transactional
    public User createUser(String username, String email, String password, String fullName, Set<RoleName> roleNames) {
        if (userRepository.findByUsername(username).isPresent()) {
            throw new IllegalArgumentException("Username already exists: " + username);
        }
        if (userRepository.findByEmail(email).isPresent()) {
            throw new IllegalArgumentException("Email already exists: " + email);
        }

        User user = new User();
        user.setUsername(username);
        user.setEmail(email);
        user.setPasswordHash(passwordEncoder.encode(password));
        user.setFullName(fullName);
        user.setIsActive(true);

        Set<Role> roles = roleNames.stream()
                .map(roleName -> roleRepository.findByName(roleName)
                        .orElseThrow(() -> new IllegalArgumentException("Role not found: " + roleName)))
                .collect(Collectors.toSet());
        user.setRoles(roles);

        return userRepository.save(user);
    }

    @Transactional(readOnly = true)
    public List<User> getAllUsers() {
        return userRepository.findAll();
    }

    @Transactional(readOnly = true)
    public User getUserById(Long id) {
        return userRepository.findById(id)
                .orElseThrow(() -> new IllegalArgumentException("User not found with id: " + id));
    }

    @Transactional
    public User updateUser(Long id, String email, String fullName) {
        User user = getUserById(id);
        if (email != null) {
            // Check if email is already taken by another user
            userRepository.findByEmail(email).ifPresent(existing -> {
                if (!existing.getId().equals(id)) {
                    throw new IllegalArgumentException("Email already in use: " + email);
                }
            });
            user.setEmail(email);
        }
        if (fullName != null) {
            user.setFullName(fullName);
        }
        return userRepository.save(user);
    }

    @Transactional
    public User deactivateUser(Long id, String currentUsername) {
        User user = getUserById(id);
        // Prevent self-deactivation
        if (currentUsername != null && currentUsername.equals(user.getUsername())) {
            throw new IllegalArgumentException("Cannot deactivate your own account");
        }
        // Prevent deactivation of last active admin
        if (user.getRoles().stream().anyMatch(r -> r.getName() == RoleName.ADMIN)) {
            long activeAdminCount = userRepository.findAll().stream()
                    .filter(u -> u.getIsActive() && u.getRoles().stream().anyMatch(r -> r.getName() == RoleName.ADMIN))
                    .count();
            if (activeAdminCount <= 1) {
                throw new IllegalArgumentException("Cannot deactivate the last active administrator");
            }
        }
        user.setIsActive(false);
        // Revoke all refresh tokens
        refreshTokenRepository.revokeAllForUser(user);
        return userRepository.save(user);
    }

    @Transactional
    public User assignRole(Long id, Set<RoleName> roleNames, String currentUsername) {
        User user = getUserById(id);
        // Validate roles are among the four approved roles (enum guarantees this, but double-check)
        for (RoleName rn : roleNames) {
            if (rn == null) throw new IllegalArgumentException("Invalid role");
        }
        // Prevent removing last active admin's ADMIN role
        boolean wasAdmin = user.getRoles().stream().anyMatch(r -> r.getName() == RoleName.ADMIN);
        boolean willBeAdmin = roleNames.contains(RoleName.ADMIN);
        if (wasAdmin && !willBeAdmin) {
            long activeAdminCount = userRepository.findAll().stream()
                    .filter(u -> u.getIsActive() && u.getRoles().stream().anyMatch(r -> r.getName() == RoleName.ADMIN))
                    .count();
            // If this user is active and is an admin, count includes them; if removing, check if others remain
            if (activeAdminCount <= 1 && Boolean.TRUE.equals(user.getIsActive())) {
                throw new IllegalArgumentException("Cannot remove ADMIN role from the last active administrator");
            }
        }
        // Prevent self-role-change (admin cannot demote themselves)
        if (currentUsername != null && currentUsername.equals(user.getUsername()) && wasAdmin && !willBeAdmin) {
            throw new IllegalArgumentException("Cannot remove your own ADMIN role");
        }
        Set<Role> roles = roleNames.stream()
                .map(roleName -> roleRepository.findByName(roleName)
                        .orElseThrow(() -> new IllegalArgumentException("Role not found: " + roleName)))
                .collect(Collectors.toSet());
        user.setRoles(roles);
        return userRepository.save(user);
    }

    @Transactional
    public User resetPassword(Long id, String newPassword) {
        User user = getUserById(id);
        user.setPasswordHash(passwordEncoder.encode(newPassword));
        user.setTokenVersion(user.getTokenVersion() + 1);
        user.setPasswordChangedAt(java.time.LocalDateTime.now());
        // Revoke all refresh tokens
        refreshTokenRepository.revokeAllForUser(user);
        return userRepository.save(user);
    }

    @Transactional(readOnly = true)
    public long countActiveAdmins() {
        return userRepository.findAll().stream()
                .filter(u -> u.getIsActive() && u.getRoles().stream().anyMatch(r -> r.getName() == RoleName.ADMIN))
                .count();
    }
}