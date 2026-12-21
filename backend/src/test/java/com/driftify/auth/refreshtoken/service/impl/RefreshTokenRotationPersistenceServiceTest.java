package com.driftify.auth.refreshtoken.service.impl;

import com.driftify.auth.refreshtoken.config.RefreshTokenProperties;
import com.driftify.auth.refreshtoken.model.RefreshToken;
import com.driftify.user.model.User;
import com.driftify.auth.refreshtoken.model.enumeration.RefreshTokenRevocationReason;
import com.driftify.auth.refreshtoken.repository.RefreshTokenRepository;
import com.driftify.auth.refreshtoken.service.RefreshTokenGenerator;
import com.driftify.auth.refreshtoken.service.RefreshTokenHasher;
import com.driftify.auth.refreshtoken.service.RefreshTokenRotationOutcome;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertAll;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class RefreshTokenRotationPersistenceServiceTest {

    private static final LocalDateTime NOW = LocalDateTime.of(2026, 12, 2, 12, 0);
    private static final Duration EXPIRATION = Duration.ofDays(30);
    private static final String CURRENT_TOKEN_HASH = "a".repeat(64);
    private static final String REPLACEMENT_TOKEN = "replacement-refresh-token";
    private static final String REPLACEMENT_TOKEN_HASH = "b".repeat(64);

    @Mock
    private RefreshTokenRepository refreshTokenRepository;

    @Mock
    private RefreshTokenGenerator refreshTokenGenerator;

    @Mock
    private RefreshTokenHasher refreshTokenHasher;

    private RefreshTokenRotationPersistenceService rotationPersistenceService;

    @BeforeEach
    void setUp() {
        Clock clock = Clock.fixed(
                Instant.parse("2026-12-02T12:00:00Z"),
                ZoneOffset.UTC
        );

        rotationPersistenceService = new RefreshTokenRotationPersistenceService(
                refreshTokenRepository,
                refreshTokenGenerator,
                refreshTokenHasher,
                new RefreshTokenProperties(EXPIRATION),
                clock
        );
    }

    @Test
    void shouldRotateActiveRefreshTokenWithinSameFamily() {
        User user = User.builder()
                .id(1L)
                .isEmailVerified(true)
                .build();

        UUID familyId = UUID.randomUUID();
        RefreshToken currentToken = createToken(user, familyId, NOW.plusDays(1));

        when(refreshTokenRepository.findByTokenHashForUpdate(CURRENT_TOKEN_HASH))
                .thenReturn(Optional.of(currentToken));

        when(refreshTokenGenerator.generate())
                .thenReturn(REPLACEMENT_TOKEN);

        when(refreshTokenHasher.hash(REPLACEMENT_TOKEN))
                .thenReturn(REPLACEMENT_TOKEN_HASH);

        RefreshTokenRotationOutcome outcome = rotationPersistenceService.rotate(CURRENT_TOKEN_HASH);

        ArgumentCaptor<RefreshToken> tokenCaptor = ArgumentCaptor.forClass(RefreshToken.class);

        verify(refreshTokenRepository).save(tokenCaptor.capture());

        RefreshToken replacementToken = tokenCaptor.getValue();

        assertAll(
                () -> assertEquals(RefreshTokenRotationOutcome.Status.ROTATED, outcome.status()),
                () -> assertSame(user, outcome.user()),
                () -> assertEquals(REPLACEMENT_TOKEN, outcome.refreshToken().value()),
                () -> assertEquals(NOW.plus(EXPIRATION), outcome.refreshToken().expiresAt()),
                () -> assertEquals(NOW, currentToken.getRevokedAt()),
                () -> assertEquals(RefreshTokenRevocationReason.ROTATED, currentToken.getRevocationReason()),
                () -> assertSame(user, replacementToken.getUser()),
                () -> assertEquals(familyId, replacementToken.getFamilyId()),
                () -> assertEquals(REPLACEMENT_TOKEN_HASH, replacementToken.getTokenHash()),
                () -> assertEquals(NOW, replacementToken.getCreatedAt()),
                () -> assertEquals(NOW.plus(EXPIRATION), replacementToken.getExpiresAt()),
                () -> assertNull(replacementToken.getRevokedAt()),
                () -> assertNull(replacementToken.getRevocationReason())
        );

        verify(refreshTokenRepository, never()).revokeActiveFamilyTokens(
                any(),
                any(),
                any()
        );
    }

    @Test
    void shouldRevokeActiveFamilyWhenRotatedTokenIsReused() {
        User user = User.builder()
                .id(1L)
                .build();

        UUID familyId = UUID.randomUUID();
        RefreshToken reusedToken = createToken(user, familyId, NOW.plusDays(1));
        reusedToken.setRevokedAt(NOW.minusMinutes(1));
        reusedToken.setRevocationReason(RefreshTokenRevocationReason.ROTATED);

        when(refreshTokenRepository.findByTokenHashForUpdate(CURRENT_TOKEN_HASH))
                .thenReturn(Optional.of(reusedToken));

        when(refreshTokenRepository.revokeActiveFamilyTokens(
                familyId,
                NOW,
                RefreshTokenRevocationReason.REUSE_DETECTED
        )).thenReturn(1);

        RefreshTokenRotationOutcome outcome = rotationPersistenceService.rotate(CURRENT_TOKEN_HASH);

        assertAll(
                () -> assertEquals(RefreshTokenRotationOutcome.Status.REUSE_DETECTED, outcome.status()),
                () -> assertSame(user, outcome.user()),
                () -> assertEquals(familyId, outcome.familyId()),
                () -> assertEquals(1, outcome.revokedTokenCount())
        );

        verify(refreshTokenRepository).lockActiveFamilyTokens(familyId);

        verify(refreshTokenRepository).revokeActiveFamilyTokens(
                familyId,
                NOW,
                RefreshTokenRevocationReason.REUSE_DETECTED
        );

        verify(refreshTokenRepository, never()).save(any(RefreshToken.class));

        verifyNoInteractions(
                refreshTokenGenerator,
                refreshTokenHasher
        );
    }

    @Test
    void shouldRejectExpiredRefreshTokenWithoutCreatingReplacement() {
        RefreshToken expiredToken = createToken(
                User.builder().id(1L).build(),
                UUID.randomUUID(),
                NOW
        );

        when(refreshTokenRepository.findByTokenHashForUpdate(CURRENT_TOKEN_HASH))
                .thenReturn(Optional.of(expiredToken));

        RefreshTokenRotationOutcome outcome = rotationPersistenceService.rotate(CURRENT_TOKEN_HASH);

        assertEquals(RefreshTokenRotationOutcome.Status.INVALID, outcome.status());

        verify(refreshTokenRepository, never()).save(any(RefreshToken.class));

        verifyNoInteractions(
                refreshTokenGenerator,
                refreshTokenHasher
        );
    }

    @Test
    void shouldRejectRefreshTokenForUnverifiedAccountWithoutRotatingIt() {
        RefreshToken currentToken = createToken(
                User.builder()
                        .id(1L)
                        .isEmailVerified(false)
                        .build(),
                UUID.randomUUID(),
                NOW.plusDays(1)
        );

        when(refreshTokenRepository.findByTokenHashForUpdate(CURRENT_TOKEN_HASH))
                .thenReturn(Optional.of(currentToken));

        RefreshTokenRotationOutcome outcome = rotationPersistenceService.rotate(CURRENT_TOKEN_HASH);

        assertAll(
                () -> assertEquals(RefreshTokenRotationOutcome.Status.ACCOUNT_DISABLED, outcome.status()),
                () -> assertNull(currentToken.getRevokedAt()),
                () -> assertNull(currentToken.getRevocationReason())
        );

        verify(refreshTokenRepository, never()).save(any(RefreshToken.class));

        verifyNoInteractions(
                refreshTokenGenerator,
                refreshTokenHasher
        );
    }

    @Test
    void shouldRejectUnknownRefreshToken() {
        when(refreshTokenRepository.findByTokenHashForUpdate(CURRENT_TOKEN_HASH))
                .thenReturn(Optional.empty());

        RefreshTokenRotationOutcome outcome = rotationPersistenceService.rotate(CURRENT_TOKEN_HASH);

        assertEquals(RefreshTokenRotationOutcome.Status.INVALID, outcome.status());

        verify(refreshTokenRepository, never()).save(any(RefreshToken.class));

        verifyNoInteractions(
                refreshTokenGenerator,
                refreshTokenHasher
        );
    }

    private RefreshToken createToken(User user, UUID familyId, LocalDateTime expiresAt) {
        return RefreshToken.builder()
                .id(1L)
                .user(user)
                .tokenHash(CURRENT_TOKEN_HASH)
                .familyId(familyId)
                .createdAt(NOW.minusDays(1))
                .expiresAt(expiresAt)
                .build();
    }
}
