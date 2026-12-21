package com.driftify.auth.refreshtoken.service.impl;

import com.driftify.auth.refreshtoken.model.RefreshToken;
import com.driftify.auth.refreshtoken.model.enumeration.RefreshTokenRevocationReason;
import com.driftify.auth.refreshtoken.repository.RefreshTokenRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class RefreshTokenRevocationPersistenceServiceTest {

    private static final String TOKEN_HASH = "a".repeat(64);
    private static final LocalDateTime NOW = LocalDateTime.of(2026, 12, 2, 12, 0);

    @Mock
    private RefreshTokenRepository refreshTokenRepository;

    private RefreshTokenRevocationPersistenceService revocationPersistenceService;

    @BeforeEach
    void setUp() {
        Clock clock = Clock.fixed(
                Instant.parse("2026-12-02T12:00:00Z"),
                ZoneOffset.UTC
        );

        revocationPersistenceService = new RefreshTokenRevocationPersistenceService(
                refreshTokenRepository,
                clock
        );
    }

    @Test
    void shouldRevokeActiveRefreshTokensInCurrentFamilyOnLogout() {
        UUID familyId = UUID.randomUUID();
        RefreshToken refreshToken = RefreshToken.builder()
                .id(1L)
                .familyId(familyId)
                .tokenHash(TOKEN_HASH)
                .build();

        when(refreshTokenRepository.findByTokenHashForUpdate(TOKEN_HASH))
                .thenReturn(Optional.of(refreshToken));

        when(refreshTokenRepository.revokeActiveFamilyTokens(
                familyId,
                NOW,
                RefreshTokenRevocationReason.LOGOUT
        )).thenReturn(1);

        int revokedTokenCount = revocationPersistenceService.revokeForLogout(TOKEN_HASH);

        assertEquals(1, revokedTokenCount);

        verify(refreshTokenRepository).lockActiveFamilyTokens(familyId);
        verify(refreshTokenRepository).revokeActiveFamilyTokens(
                familyId,
                NOW,
                RefreshTokenRevocationReason.LOGOUT
        );
    }

    @Test
    void shouldTreatUnknownRefreshTokenAsSuccessfulLogout() {
        when(refreshTokenRepository.findByTokenHashForUpdate(TOKEN_HASH))
                .thenReturn(Optional.empty());

        int revokedTokenCount = revocationPersistenceService.revokeForLogout(TOKEN_HASH);

        assertEquals(0, revokedTokenCount);

        verify(refreshTokenRepository, never()).lockActiveFamilyTokens(any(UUID.class));
        verify(refreshTokenRepository, never()).revokeActiveFamilyTokens(
                any(UUID.class),
                any(LocalDateTime.class),
                any(RefreshTokenRevocationReason.class)
        );
    }
}
