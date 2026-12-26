package com.ricemill.management.security.service;

import com.ricemill.management.common.exception.ResourceNotFoundException;
import com.ricemill.management.security.dto.CreateStaffRequest;
import com.ricemill.management.security.entity.Role;
import com.ricemill.management.security.entity.User;
import com.ricemill.management.security.enums.RoleName;
import com.ricemill.management.security.repository.RoleRepository;
import com.ricemill.management.security.repository.RefreshTokenRepository;
import com.ricemill.management.security.repository.UserRepository;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.EnumSet;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.stream.Collectors;

@Service
public class UserService {

    public static final Set<RoleName> ALLOWED_STAFF_ROLES = EnumSet.of(
            RoleName.MANAGER,
            RoleName.ACCOUNTANT,
            RoleName.OPERATOR
    );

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

    /**
     * ADMIN-only staff account creation. Strictly allows MANAGER, ACCOUNTANT, or OPERATOR only
     * and forces password change on first login ({@code mustChangePassword = true}).
     */
    @Transactional
    public User createStaffUser(CreateStaffRequest request) {
        RoleName requestedRole = request.getRole();
        if (requestedRole == null || !ALLOWED_STAFF_ROLES.contains(requestedRole)) {
            throw new IllegalArgumentException(
                    "Invalid staff role. Allowed roles are: MANAGER, ACCOUNTANT, OPERATOR");
        }

        String fullName = request.getFullName().trim().replaceAll("\\s+", " ");
        String username = request.getUsername().trim();
        String email = request.getEmail().trim().toLowerCase(Locale.ROOT);
        String phoneNumber = request.getPhoneNumber().trim().replaceAll("[\\s-]+", "");

        if (userRepository.findByUsername(username).isPresent()) {
            throw new DuplicateUserFieldException("username", "Username is already taken");
        }
        if (userRepository.findByEmail(email).isPresent()) {
            throw new DuplicateUserFieldException("email", "Email address is already registered");
        }
        if (userRepository.findByPhoneNumber(phoneNumber).isPresent()) {
            throw new DuplicateUserFieldException("phoneNumber", "Phone number is already registered");
        }

        Role role = roleRepository.findByName(requestedRole)
                .orElseThrow(() -> new IllegalArgumentException("Role not found: " + requestedRole));

        User user = new User();
        user.setFullName(fullName);
        user.setUsername(username);
        user.setEmail(email);
        user.setPhoneNumber(phoneNumber);
        user.setPasswordHash(passwordEncoder.encode(request.getTemporaryPassword()));
        user.setIsActive(true);
        user.setMustChangePassword(true);
        user.setRoles(new HashSet<>(Set.of(role)));

        return userRepository.save(user);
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
        // Flush user update before clearing persistence context via bulk token revoke
        User saved = userRepository.saveAndFlush(user);
        refreshTokenRepository.revokeAllForUserById(user.getId());
        return saved;
    }

    /**
     * ADMIN-only reactivation of a deactivated user account.
     * Preserves existing roles, passwordHash, and mustChangePassword flag.
     * Increments tokenVersion and ensures all refresh tokens stay revoked so
     * pre-deactivation tokens can never be reused.
     */
    @Transactional
    public User activateUser(Long id) {
        User user = userRepository.findById(id)
                .orElseThrow(() -> ResourceNotFoundException.of("User", "id", id));

        if (Boolean.TRUE.equals(user.getIsActive())) {
            throw new IllegalStateException("User account is already active");
        }

        user.setIsActive(true);
        long currentVersion = user.getTokenVersion() != null ? user.getTokenVersion() : 0L;
        user.setTokenVersion(currentVersion + 1L);

        // Flush activation before clearing persistence context via bulk token revoke
        User saved = userRepository.saveAndFlush(user);
        refreshTokenRepository.revokeAllForUserById(user.getId());
        return saved;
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
        if (newPassword == null || newPassword.length() < 8 || newPassword.length() > 128) {
            throw new IllegalArgumentException("Temporary password must be between 8 and 128 characters");
        }
        User user = getUserById(id);
        user.setPasswordHash(passwordEncoder.encode(newPassword));
        user.setMustChangePassword(true);
        user.setTokenVersion(user.getTokenVersion() + 1);
        user.setPasswordChangedAt(java.time.LocalDateTime.now());
        // Flush user update before clearing persistence context via bulk token revoke
        User saved = userRepository.saveAndFlush(user);
        refreshTokenRepository.revokeAllForUserById(user.getId());
        return saved;
    }

    @Transactional(readOnly = true)
    public long countActiveAdmins() {
        return userRepository.findAll().stream()
                .filter(u -> u.getIsActive() && u.getRoles().stream().anyMatch(r -> r.getName() == RoleName.ADMIN))
                .count();
    }

    public static class DuplicateUserFieldException extends RuntimeException {
        private final String field;

        public DuplicateUserFieldException(String field, String message) {
            super(message);
            this.field = field;
        }

        public String getField() {
            return field;
        }
    }
}