package com.ricemill.management.security;

import com.ricemill.management.security.config.LegacyAdminRecoveryRunner;
import com.ricemill.management.security.entity.Role;
import com.ricemill.management.security.entity.User;
import com.ricemill.management.security.enums.RoleName;
import com.ricemill.management.security.repository.RoleRepository;
import com.ricemill.management.security.repository.UserRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;

import java.util.HashSet;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest
@ActiveProfiles("test")
@Transactional
class LegacyAdminRecoveryRunnerTest {

    @Autowired
    private LegacyAdminRecoveryRunner recoveryRunner;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private RoleRepository roleRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @Test
    void recoversUnmigratedLegacyAdminAndDisablesItselfAfterward() {
        Role adminRole = roleRepository.findByName(RoleName.ADMIN).orElseThrow();

        User legacy = new User();
        legacy.setUsername("admin");
        legacy.setEmail("admin@ricemill.local");
        legacy.setFullName("System Administrator");
        legacy.setPasswordHash(passwordEncoder.encode("UnknownOldPass@99"));
        legacy.setPhoneNumber(null);
        legacy.setIsActive(true);
        legacy.setTokenVersion(0L);
        legacy.setRoles(new HashSet<>(Set.of(adminRole)));
        userRepository.saveAndFlush(legacy);

        boolean recovered = recoveryRunner.recoverIfEligible(
                "Mill Owner",
                "admin",
                "owner@myricemill.com",
                "+91 9876543210",
                "OwnerNewPass@123"
        );
        assertTrue(recovered);

        User updated = userRepository.findByUsername("admin").orElseThrow();
        assertEquals("Mill Owner", updated.getFullName());
        assertEquals("owner@myricemill.com", updated.getEmail());
        assertEquals("+919876543210", updated.getPhoneNumber());
        assertEquals(1L, updated.getTokenVersion());
        assertNotNull(updated.getPasswordChangedAt());
        assertTrue(passwordEncoder.matches("OwnerNewPass@123", updated.getPasswordHash()));
        assertFalse(passwordEncoder.matches("UnknownOldPass@99", updated.getPasswordHash()));

        // Running again must safely skip because the account is already initialized.
        boolean secondRun = recoveryRunner.recoverIfEligible(
                "Attacker",
                "admin",
                "attacker@evil.com",
                "+91 9000000000",
                "AttackerPass@123"
        );
        assertFalse(secondRun);

        User unchanged = userRepository.findByUsername("admin").orElseThrow();
        assertEquals("owner@myricemill.com", unchanged.getEmail());
        assertTrue(passwordEncoder.matches("OwnerNewPass@123", unchanged.getPasswordHash()));
    }

    @Test
    void doesNothingWhenNoLegacyAdminExists() {
        boolean recovered = recoveryRunner.recoverIfEligible(
                "Mill Owner",
                "admin",
                "owner@myricemill.com",
                "+91 9876543210",
                "OwnerNewPass@123"
        );
        assertFalse(recovered);
    }
}
