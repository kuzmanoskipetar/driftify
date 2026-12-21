package com.driftify.auth.refreshtoken.service.impl;

import com.driftify.auth.refreshtoken.config.RefreshTokenProperties;
import com.driftify.auth.refreshtoken.model.RefreshToken;
import com.driftify.auth.refreshtoken.model.enumeration.RefreshTokenRevocationReason;
import com.driftify.auth.refreshtoken.repository.RefreshTokenRepository;
import com.driftify.auth.refreshtoken.service.IssuedRefreshToken;
import com.driftify.auth.refreshtoken.service.RefreshTokenGenerator;
import com.driftify.auth.refreshtoken.service.RefreshTokenHasher;
import com.driftify.auth.refreshtoken.service.RefreshTokenRotationOutcome;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.LocalDateTime;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class RefreshTokenRotationPersistenceService {

    private final RefreshTokenRepository refreshTokenRepository;
    private final RefreshTokenGenerator refreshTokenGenerator;
    private final RefreshTokenHasher refreshTokenHasher;
    private final RefreshTokenProperties refreshTokenProperties;
    private final Clock clock;

    @Transactional
    public RefreshTokenRotationOutcome rotate(String tokenHash) {
        RefreshToken currentToken = refreshTokenRepository
                .findByTokenHashForUpdate(tokenHash)
                .orElse(null);

        if (currentToken == null) {
            return RefreshTokenRotationOutcome.invalid();
        }

        LocalDateTime now = LocalDateTime.now(clock);

        if (currentToken.getRevokedAt() != null) {
            return handleTokenReuse(currentToken, now);
        }

        if (isExpired(currentToken, now)) {
            return RefreshTokenRotationOutcome.invalid();
        }

        if (!currentToken.getUser().isEnabled()) {
            return RefreshTokenRotationOutcome.accountDisabled();
        }

        return rotateActiveToken(currentToken, now);
    }

    private RefreshTokenRotationOutcome handleTokenReuse(RefreshToken currentToken, LocalDateTime now) {
        UUID familyId = currentToken.getFamilyId();

        refreshTokenRepository.lockActiveFamilyTokens(familyId);

        int revokedTokenCount = refreshTokenRepository.revokeActiveFamilyTokens(
                familyId,
                now,
                RefreshTokenRevocationReason.REUSE_DETECTED
        );

        return RefreshTokenRotationOutcome.reuseDetected(
                currentToken.getUser(),
                familyId,
                revokedTokenCount
        );
    }

    private boolean isExpired(RefreshToken refreshToken, LocalDateTime now) {
        return !refreshToken.getExpiresAt().isAfter(now);
    }

    private RefreshTokenRotationOutcome rotateActiveToken(RefreshToken currentToken, LocalDateTime now) {
        currentToken.setRevokedAt(now);
        currentToken.setRevocationReason(RefreshTokenRevocationReason.ROTATED);

        String replacementRawToken = refreshTokenGenerator.generate();
        String replacementTokenHash = refreshTokenHasher.hash(replacementRawToken);
        LocalDateTime replacementExpiresAt = now.plus(refreshTokenProperties.expiration());

        RefreshToken replacementToken = RefreshToken.builder()
                .user(currentToken.getUser())
                .tokenHash(replacementTokenHash)
                .familyId(currentToken.getFamilyId())
                .createdAt(now)
                .expiresAt(replacementExpiresAt)
                .build();

        refreshTokenRepository.save(replacementToken);

        return RefreshTokenRotationOutcome.rotated(
                currentToken.getUser(),
                new IssuedRefreshToken(replacementRawToken, replacementExpiresAt)
        );
    }
}
