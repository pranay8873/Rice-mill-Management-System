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
        refreshTokenRepository.revokeAllForUserById(user.getId());
    }

    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void revokeAllForUserById(Long userId) {
        java.util.List<com.ricemill.management.security.entity.RefreshToken> tokens =
                refreshTokenRepository.findAll().stream()
                        .filter(t -> t.getUser().getId().equals(userId))
                        .collect(java.util.stream.Collectors.toList());
        for (com.ricemill.management.security.entity.RefreshToken t : tokens) {
            t.setRevoked(true);
            refreshTokenRepository.save(t);
        }
        refreshTokenRepository.flush();
    }
}
