package com.driftify.auth.email.service.impl;

import com.driftify.auth.email.exception.InvalidEmailVerificationTokenException;
import com.driftify.auth.email.model.EmailVerificationToken;
import com.driftify.user.model.User;
import com.driftify.auth.email.repository.EmailVerificationTokenRepository;
import com.driftify.user.repository.UserRepository;
import com.driftify.auth.email.service.EmailVerificationTokenIssuanceService;
import com.driftify.auth.email.service.EmailVerificationRequestedEvent;
import com.driftify.auth.email.service.EmailVerificationTokenHasher;
import com.driftify.auth.email.service.IssuedEmailVerificationToken;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.context.ApplicationEventPublisher;

import java.time.Clock;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class EmailVerificationServiceImplTest {

    private static final String RAW_TOKEN = "raw-email-verification-token";
    private static final String TOKEN_HASH = "a".repeat(64);
    private static final String EMAIL = "drift.user@example.com";
    private static final LocalDateTime CURRENT_TIME = LocalDateTime.of(2026, 12, 11, 12, 0);

    @Mock
    private EmailVerificationTokenRepository emailVerificationTokenRepository;

    @Mock
    private EmailVerificationTokenHasher tokenHasher;

    @Mock
    private UserRepository userRepository;

    @Mock
    private EmailVerificationTokenIssuanceService tokenIssuanceService;

    @Mock
    private ApplicationEventPublisher eventPublisher;

    private EmailVerificationServiceImpl emailVerificationService;

    @BeforeEach
    void setUp() {
        Clock clock = Clock.fixed(
                CURRENT_TIME.toInstant(ZoneOffset.UTC),
                ZoneOffset.UTC
        );

        emailVerificationService = new EmailVerificationServiceImpl(
                emailVerificationTokenRepository,
                userRepository,
                tokenHasher,
                tokenIssuanceService,
                eventPublisher,
                clock
        );
    }

    @Test
    void shouldVerifyEmailWithActiveToken() {
        User user = User.builder()
                .isEmailVerified(false)
                .build();
        EmailVerificationToken token = createToken(user);

        when(tokenHasher.hash(RAW_TOKEN))
                .thenReturn(TOKEN_HASH);
        when(emailVerificationTokenRepository.findByTokenHashForUpdate(TOKEN_HASH))
                .thenReturn(Optional.of(token));

        emailVerificationService.verify(RAW_TOKEN);

        assertAll(
                () -> assertEquals(CURRENT_TIME, token.getVerifiedAt()),
                () -> assertTrue(user.isEmailVerified())
        );
    }

    @Test
    void shouldRejectBlankTokenBeforeHashing() {
        InvalidEmailVerificationTokenException exception = assertThrows(
                InvalidEmailVerificationTokenException.class,
                () -> emailVerificationService.verify(" ")
        );

        assertEquals(
                "Invalid or expired email verification token",
                exception.getMessage()
        );

        verifyNoInteractions(
                tokenHasher,
                emailVerificationTokenRepository
        );
    }

    @Test
    void shouldRejectUnknownToken() {
        when(tokenHasher.hash(RAW_TOKEN))
                .thenReturn(TOKEN_HASH);
        when(emailVerificationTokenRepository.findByTokenHashForUpdate(TOKEN_HASH))
                .thenReturn(Optional.empty());

        assertThrows(
                InvalidEmailVerificationTokenException.class,
                () -> emailVerificationService.verify(RAW_TOKEN)
        );
    }

    @Test
    void shouldRejectExpiredToken() {
        EmailVerificationToken token = createToken(User.builder().build());
        token.setExpiresAt(CURRENT_TIME);

        stubToken(token);

        assertThrows(
                InvalidEmailVerificationTokenException.class,
                () -> emailVerificationService.verify(RAW_TOKEN)
        );

        assertNull(token.getVerifiedAt());
    }

    @Test
    void shouldRejectInvalidatedToken() {
        User user = User.builder()
                .isEmailVerified(false)
                .build();
        EmailVerificationToken token = createToken(user);
        token.setInvalidatedAt(CURRENT_TIME.minusHours(1));

        stubToken(token);

        assertThrows(
                InvalidEmailVerificationTokenException.class,
                () -> emailVerificationService.verify(RAW_TOKEN)
        );

        assertAll(
                () -> assertNull(token.getVerifiedAt()),
                () -> assertFalse(user.isEmailVerified())
        );
    }

    @Test
    void shouldRejectAlreadyUsedToken() {
        User user = User.builder()
                .isEmailVerified(true)
                .build();
        EmailVerificationToken token = createToken(user);
        token.setVerifiedAt(CURRENT_TIME.minusHours(1));

        stubToken(token);

        assertThrows(
                InvalidEmailVerificationTokenException.class,
                () -> emailVerificationService.verify(RAW_TOKEN)
        );
    }

    @Test
    void shouldIssueReplacementTokenAndRequestDeliveryForUnverifiedUser() {
        User user = User.builder()
                .id(100L)
                .firstName("John")
                .email(EMAIL)
                .isEmailVerified(false)
                .build();
        IssuedEmailVerificationToken issuedToken = new IssuedEmailVerificationToken(
                RAW_TOKEN,
                CURRENT_TIME.plusHours(24)
        );

        when(userRepository.findUserByEmailIgnoreCase(EMAIL))
                .thenReturn(Optional.of(user));
        when(tokenIssuanceService.issueToken(100L))
                .thenReturn(issuedToken);

        emailVerificationService.resend("  DRIFT.USER@EXAMPLE.COM  ");

        verify(tokenIssuanceService).issueToken(100L);
        verify(eventPublisher).publishEvent(new EmailVerificationRequestedEvent(
                EMAIL,
                "John",
                RAW_TOKEN,
                CURRENT_TIME.plusHours(24)
        ));
    }

    @Test
    void shouldSilentlyIgnoreResendForUnknownEmail() {
        when(userRepository.findUserByEmailIgnoreCase(EMAIL))
                .thenReturn(Optional.empty());

        emailVerificationService.resend(EMAIL);

        verifyNoInteractions(
                tokenIssuanceService,
                eventPublisher
        );
    }

    @Test
    void shouldSilentlyIgnoreResendForVerifiedUser() {
        User user = User.builder()
                .email(EMAIL)
                .isEmailVerified(true)
                .build();

        when(userRepository.findUserByEmailIgnoreCase(EMAIL))
                .thenReturn(Optional.of(user));

        emailVerificationService.resend(EMAIL);

        verifyNoInteractions(
                tokenIssuanceService,
                eventPublisher
        );
    }

    private EmailVerificationToken createToken(User user) {
        return EmailVerificationToken.builder()
                .user(user)
                .tokenHash(TOKEN_HASH)
                .createdAt(CURRENT_TIME.minusHours(1))
                .expiresAt(CURRENT_TIME.plusHours(23))
                .build();
    }

    private void stubToken(EmailVerificationToken token) {
        when(tokenHasher.hash(RAW_TOKEN))
                .thenReturn(TOKEN_HASH);
        when(emailVerificationTokenRepository.findByTokenHashForUpdate(TOKEN_HASH))
                .thenReturn(Optional.of(token));
    }
}
