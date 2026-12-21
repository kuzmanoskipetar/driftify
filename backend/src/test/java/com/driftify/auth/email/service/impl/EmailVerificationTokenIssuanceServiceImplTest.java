package com.driftify.auth.email.service.impl;

import com.driftify.auth.email.config.EmailVerificationProperties;
import com.driftify.exception.InvalidOperationException;
import com.driftify.user.exception.UserNotFoundException;
import com.driftify.auth.email.model.EmailVerificationToken;
import com.driftify.user.model.User;
import com.driftify.auth.email.repository.EmailVerificationTokenRepository;
import com.driftify.user.repository.UserRepository;
import com.driftify.auth.email.service.EmailVerificationTokenGenerator;
import com.driftify.auth.email.service.EmailVerificationTokenHasher;
import com.driftify.auth.email.service.IssuedEmailVerificationToken;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.net.URI;
import java.time.Clock;
import java.time.Duration;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class EmailVerificationTokenIssuanceServiceImplTest {

    private static final Long USER_ID = 100L;
    private static final String RAW_TOKEN = "raw-email-verification-token";
    private static final String TOKEN_HASH = "a".repeat(64);
    private static final LocalDateTime CURRENT_TIME = LocalDateTime.of(2026, 12, 10, 12, 0);

    @Mock
    private EmailVerificationTokenRepository emailVerificationTokenRepository;

    @Mock
    private UserRepository userRepository;

    @Mock
    private EmailVerificationTokenGenerator tokenGenerator;

    @Mock
    private EmailVerificationTokenHasher tokenHasher;

    private EmailVerificationTokenIssuanceServiceImpl tokenIssuanceService;

    @BeforeEach
    void setUp() {
        EmailVerificationProperties properties =
                new EmailVerificationProperties(
                        Duration.ofHours(24),
                        URI.create("http://localhost:5173/verify-email"),
                        "no-reply@driftify.test"
                );
        Clock clock = Clock.fixed(
                CURRENT_TIME.toInstant(ZoneOffset.UTC),
                ZoneOffset.UTC
        );

        tokenIssuanceService = new EmailVerificationTokenIssuanceServiceImpl(
                emailVerificationTokenRepository,
                userRepository,
                tokenGenerator,
                tokenHasher,
                properties,
                clock
        );
    }

    @Test
    void shouldInvalidatePreviousTokenPersistReplacementAndReturnRawToken() {
        User user = User.builder()
                .id(USER_ID)
                .isEmailVerified(false)
                .build();

        when(userRepository.findByIdForUpdate(USER_ID))
                .thenReturn(Optional.of(user));
        when(tokenGenerator.generate())
                .thenReturn(RAW_TOKEN);
        when(tokenHasher.hash(RAW_TOKEN))
                .thenReturn(TOKEN_HASH);

        IssuedEmailVerificationToken issuedToken = tokenIssuanceService.issueToken(USER_ID);

        ArgumentCaptor<EmailVerificationToken> tokenCaptor =
                ArgumentCaptor.forClass(EmailVerificationToken.class);

        verify(emailVerificationTokenRepository)
                .invalidateOutstandingUserTokens(USER_ID, CURRENT_TIME);
        verify(emailVerificationTokenRepository).save(tokenCaptor.capture());

        EmailVerificationToken persistedToken = tokenCaptor.getValue();

        assertAll(
                () -> assertEquals(RAW_TOKEN, issuedToken.value()),
                () -> assertEquals(CURRENT_TIME.plusHours(24), issuedToken.expiresAt()),
                () -> assertSame(user, persistedToken.getUser()),
                () -> assertEquals(TOKEN_HASH, persistedToken.getTokenHash()),
                () -> assertEquals(CURRENT_TIME, persistedToken.getCreatedAt()),
                () -> assertEquals(CURRENT_TIME.plusHours(24), persistedToken.getExpiresAt()),
                () -> assertNull(persistedToken.getVerifiedAt()),
                () -> assertNull(persistedToken.getInvalidatedAt())
        );
    }

    @Test
    void shouldRejectIssuanceForVerifiedEmail() {
        User user = User.builder()
                .id(USER_ID)
                .isEmailVerified(true)
                .build();

        when(userRepository.findByIdForUpdate(USER_ID))
                .thenReturn(Optional.of(user));

        assertThrows(
                InvalidOperationException.class,
                () -> tokenIssuanceService.issueToken(USER_ID)
        );

        verifyNoInteractions(emailVerificationTokenRepository, tokenGenerator, tokenHasher);
    }

    @Test
    void shouldRejectIssuanceForUnknownUser() {
        when(userRepository.findByIdForUpdate(USER_ID))
                .thenReturn(Optional.empty());

        assertThrows(
                UserNotFoundException.class,
                () -> tokenIssuanceService.issueToken(USER_ID)
        );

        verifyNoInteractions(emailVerificationTokenRepository, tokenGenerator, tokenHasher);
    }
}
