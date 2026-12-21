package com.driftify.auth.refreshtoken.service.impl;

import com.driftify.auth.refreshtoken.config.RefreshTokenProperties;
import com.driftify.auth.refreshtoken.model.RefreshToken;
import com.driftify.user.model.User;
import com.driftify.auth.refreshtoken.repository.RefreshTokenRepository;
import com.driftify.user.repository.UserRepository;
import com.driftify.auth.refreshtoken.service.IssuedRefreshToken;
import com.driftify.auth.refreshtoken.service.RefreshTokenGenerator;
import com.driftify.auth.refreshtoken.service.RefreshTokenHasher;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.dao.DataIntegrityViolationException;

import java.time.Clock;
import java.time.Duration;
import java.time.LocalDateTime;
import java.time.ZoneOffset;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class RefreshTokenIssuanceServiceImplTest {

    private static final Long USER_ID = 100L;

    private static final String RAW_TOKEN = "raw-refresh-token";

    private static final String TOKEN_HASH = "a".repeat(64);

    private static final LocalDateTime CURRENT_TIME = LocalDateTime.of(2026, 12, 2, 12, 0);

    private static final Duration REFRESH_TOKEN_EXPIRATION = Duration.ofDays(30);

    @Mock
    private RefreshTokenRepository refreshTokenRepository;

    @Mock
    private UserRepository userRepository;

    @Mock
    private RefreshTokenGenerator refreshTokenGenerator;

    @Mock
    private RefreshTokenHasher refreshTokenHasher;

    private RefreshTokenIssuanceServiceImpl refreshTokenIssuanceService;

    @BeforeEach
    void setUp() {
        RefreshTokenProperties refreshTokenProperties =
                new RefreshTokenProperties(REFRESH_TOKEN_EXPIRATION);
        Clock clock = Clock.fixed(
                CURRENT_TIME.toInstant(ZoneOffset.UTC),
                ZoneOffset.UTC
        );

        refreshTokenIssuanceService = new RefreshTokenIssuanceServiceImpl(
                refreshTokenRepository,
                userRepository,
                refreshTokenGenerator,
                refreshTokenHasher,
                refreshTokenProperties,
                clock
        );
    }

    @Test
    void shouldGenerateHashPersistAndReturnRawRefreshToken() {
        User userReference = User.builder()
                .id(USER_ID)
                .build();

        when(userRepository.getReferenceById(USER_ID))
                .thenReturn(userReference);
        when(refreshTokenGenerator.generate())
                .thenReturn(RAW_TOKEN);
        when(refreshTokenHasher.hash(RAW_TOKEN))
                .thenReturn(TOKEN_HASH);

        IssuedRefreshToken issuedToken = refreshTokenIssuanceService.issueToken(USER_ID);

        ArgumentCaptor<RefreshToken> tokenCaptor = ArgumentCaptor.forClass(RefreshToken.class);
        verify(refreshTokenRepository).save(tokenCaptor.capture());

        RefreshToken persistedToken = tokenCaptor.getValue();

        assertAll(
                () -> assertEquals(RAW_TOKEN, issuedToken.value()),
                () -> assertEquals(CURRENT_TIME.plusDays(30), issuedToken.expiresAt()),
                () -> assertSame(userReference, persistedToken.getUser()),
                () -> assertEquals(TOKEN_HASH, persistedToken.getTokenHash()),
                () -> assertNotNull(persistedToken.getFamilyId()),
                () -> assertEquals(CURRENT_TIME, persistedToken.getCreatedAt()),
                () -> assertEquals(CURRENT_TIME.plusDays(30), persistedToken.getExpiresAt()),
                () -> assertNull(persistedToken.getRevokedAt()),
                () -> assertNull(persistedToken.getRevocationReason())
        );

        verify(refreshTokenHasher).hash(RAW_TOKEN);
    }

    @Test
    void shouldNotCompleteIssuanceWhenPersistenceFails() {
        User userReference = User.builder()
                .id(USER_ID)
                .build();

        when(userRepository.getReferenceById(USER_ID))
                .thenReturn(userReference);
        when(refreshTokenGenerator.generate())
                .thenReturn(RAW_TOKEN);
        when(refreshTokenHasher.hash(RAW_TOKEN))
                .thenReturn(TOKEN_HASH);
        when(refreshTokenRepository.save(any(RefreshToken.class)))
                .thenThrow(new DataIntegrityViolationException("Token could not be persisted"));

        assertThrows(
                DataIntegrityViolationException.class,
                () -> refreshTokenIssuanceService.issueToken(USER_ID)
        );
    }
}
