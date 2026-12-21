package com.driftify.auth.passwordreset.service.impl;

import com.driftify.auth.passwordreset.config.PasswordResetProperties;
import com.driftify.auth.passwordreset.model.PasswordResetToken;
import com.driftify.user.model.User;
import com.driftify.auth.passwordreset.repository.PasswordResetTokenRepository;
import com.driftify.user.repository.UserRepository;
import com.driftify.auth.passwordreset.service.IssuedPasswordResetToken;
import com.driftify.auth.passwordreset.service.PasswordResetTokenGenerator;
import com.driftify.auth.passwordreset.service.PasswordResetTokenHasher;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.net.URI;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class PasswordResetTokenIssuanceServiceImplTest {

    private static final Long USER_ID = 2L;
    private static final String RAW_TOKEN = "raw-password-reset-token";
    private static final String TOKEN_HASH = "a".repeat(64);
    private static final LocalDateTime NOW = LocalDateTime.of(2026, 12, 14, 14, 0);

    @Mock
    private PasswordResetTokenRepository passwordResetTokenRepository;

    @Mock
    private UserRepository userRepository;

    @Mock
    private PasswordResetTokenGenerator tokenGenerator;

    @Mock
    private PasswordResetTokenHasher tokenHasher;

    private PasswordResetTokenIssuanceServiceImpl tokenIssuanceService;

    @BeforeEach
    void setUp() {
        PasswordResetProperties properties = new PasswordResetProperties(
                Duration.ofMinutes(30),
                URI.create("http://localhost:5173/reset-password"),
                "no-reply@driftify.test"
        );

        Clock clock = Clock.fixed(
                Instant.parse("2026-12-14T14:00:00Z"),
                ZoneOffset.UTC
        );

        tokenIssuanceService = new PasswordResetTokenIssuanceServiceImpl(
                passwordResetTokenRepository,
                userRepository,
                tokenGenerator,
                tokenHasher,
                properties,
                clock
        );
    }

    @Test
    void shouldInvalidateOutstandingTokensAndIssueNewPasswordResetToken() {
        User user = User.builder()
                .id(USER_ID)
                .build();

        when(userRepository.findByIdForUpdate(USER_ID))
                .thenReturn(Optional.of(user));

        when(tokenGenerator.generate())
                .thenReturn(RAW_TOKEN);

        when(tokenHasher.hash(RAW_TOKEN))
                .thenReturn(TOKEN_HASH);

        IssuedPasswordResetToken issuedToken = tokenIssuanceService.issueToken(USER_ID);

        assertAll(
                () -> assertEquals(RAW_TOKEN, issuedToken.value()),
                () -> assertEquals(NOW.plusMinutes(30), issuedToken.expiresAt())
        );

        verify(passwordResetTokenRepository).invalidateOutstandingUserTokens(USER_ID, NOW);

        ArgumentCaptor<PasswordResetToken> tokenCaptor =
                ArgumentCaptor.forClass(PasswordResetToken.class);

        verify(passwordResetTokenRepository).save(tokenCaptor.capture());

        PasswordResetToken savedToken = tokenCaptor.getValue();

        assertAll(
                () -> assertSame(user, savedToken.getUser()),
                () -> assertEquals(TOKEN_HASH, savedToken.getTokenHash()),
                () -> assertEquals(NOW, savedToken.getCreatedAt()),
                () -> assertEquals(NOW.plusMinutes(30), savedToken.getExpiresAt()),
                () -> assertNull(savedToken.getUsedAt()),
                () -> assertNull(savedToken.getInvalidatedAt())
        );
    }
}
