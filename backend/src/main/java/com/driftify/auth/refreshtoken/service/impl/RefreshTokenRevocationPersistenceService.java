package com.driftify.auth.refreshtoken.service.impl;

import com.driftify.auth.refreshtoken.model.RefreshToken;
import com.driftify.auth.refreshtoken.model.enumeration.RefreshTokenRevocationReason;
import com.driftify.auth.refreshtoken.repository.RefreshTokenRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.LocalDateTime;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class RefreshTokenRevocationPersistenceService {

    private final RefreshTokenRepository refreshTokenRepository;
    private final Clock clock;

    @Transactional
    public int revokeForLogout(String tokenHash) {
        RefreshToken refreshToken = refreshTokenRepository
                .findByTokenHashForUpdate(tokenHash)
                .orElse(null);

        if (refreshToken == null) {
            return 0;
        }

        UUID familyId = refreshToken.getFamilyId();
        refreshTokenRepository.lockActiveFamilyTokens(familyId);

        return refreshTokenRepository.revokeActiveFamilyTokens(
                familyId,
                LocalDateTime.now(clock),
                RefreshTokenRevocationReason.LOGOUT
        );
    }
}
