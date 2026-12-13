package com.driftify.service.imple;

import com.driftify.config.RefreshTokenProperties;
import com.driftify.model.RefreshToken;
import com.driftify.model.enumeration.RefreshTokenRevocationReason;
import com.driftify.repository.RefreshTokenRepository;
import com.driftify.service.auth.IssuedRefreshToken;
import com.driftify.service.auth.RefreshTokenGenerator;
import com.driftify.service.auth.RefreshTokenHasher;
import com.driftify.service.auth.RefreshTokenRotationOutcome;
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
