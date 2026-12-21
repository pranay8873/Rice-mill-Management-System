package com.ricemill.management.security.service;

import com.ricemill.management.security.entity.User;
import com.ricemill.management.security.repository.RefreshTokenRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

@Service
public class RefreshTokenRevocationService {

    private final RefreshTokenRepository refreshTokenRepository;

    public RefreshTokenRevocationService(RefreshTokenRepository refreshTokenRepository) {
        this.refreshTokenRepository = refreshTokenRepository;
    }

    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void revokeAllForUser(User user) {
        refreshTokenRepository.revokeAllForUser(user);
        refreshTokenRepository.flush();
    }

    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void revokeAllForUserById(Long userId) {
        // Use the repository's bulk update query so every token for the user is
        // updated in the database, including tokens created in the same persistence
        // context. clearAutomatically keeps the first-level cache consistent.
        int updated = refreshTokenRepository.revokeAllForUserById(userId);
        refreshTokenRepository.flush();
    }
}
