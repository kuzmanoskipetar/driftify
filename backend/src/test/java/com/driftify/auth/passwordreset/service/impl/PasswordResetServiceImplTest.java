package com.driftify.auth.passwordreset.service.impl;

import com.driftify.auth.passwordreset.exception.InvalidPasswordResetTokenException;
import com.driftify.auth.exception.NewPasswordDoesNotMatchException;
import com.driftify.auth.passwordreset.model.PasswordResetToken;
import com.driftify.user.model.User;
import com.driftify.auth.passwordreset.dto.PasswordResetConfirmRequest;
import com.driftify.auth.refreshtoken.model.enumeration.RefreshTokenRevocationReason;
import com.driftify.auth.passwordreset.repository.PasswordResetTokenRepository;
import com.driftify.auth.refreshtoken.repository.RefreshTokenRepository;
import com.driftify.user.repository.UserRepository;
import com.driftify.auth.passwordreset.service.PasswordResetTokenIssuanceService;
import com.driftify.auth.passwordreset.service.IssuedPasswordResetToken;
import com.driftify.auth.passwordreset.service.PasswordResetRequestedEvent;
import com.driftify.auth.passwordreset.service.PasswordResetTokenHasher;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InOrder;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class PasswordResetServiceImplTest {

    private static final Long USER_ID = 2L;
    private static final String EMAIL = "drift.user@example.com";
    private static final String RAW_TOKEN = "raw-password-reset-token";
    private static final String TOKEN_HASH = "a".repeat(64);
    private static final String CURRENT_PASSWORD_HASH = "encoded-current-password";
    private static final String NEW_PASSWORD = "NewPassword1!";
    private static final String NEW_PASSWORD_HASH = "encoded-new-password";
    private static final LocalDateTime NOW = LocalDateTime.of(2026, 12, 14, 14, 0);

    @Mock
    private PasswordResetTokenRepository passwordResetTokenRepository;

    @Mock
    private RefreshTokenRepository refreshTokenRepository;

    @Mock
    private UserRepository userRepository;

    @Mock
    private PasswordResetTokenHasher tokenHasher;

    @Mock
    private PasswordResetTokenIssuanceService tokenIssuanceService;

    @Mock
    private PasswordEncoder passwordEncoder;

    @Mock
    private ApplicationEventPublisher eventPublisher;

    private PasswordResetServiceImpl passwordResetService;

    @BeforeEach
    void setUp() {
        Clock clock = Clock.fixed(
                Instant.parse("2026-12-14T14:00:00Z"),
                ZoneOffset.UTC
        );

        passwordResetService = new PasswordResetServiceImpl(
                passwordResetTokenRepository,
                refreshTokenRepository,
                userRepository,
                tokenHasher,
                tokenIssuanceService,
                passwordEncoder,
                eventPublisher,
                clock
        );
    }

    @Test
    void shouldIssuePasswordResetTokenAndPublishDeliveryEvent() {
        User user = createUser();
        IssuedPasswordResetToken issuedToken = new IssuedPasswordResetToken(
                RAW_TOKEN,
                NOW.plusMinutes(30)
        );

        when(userRepository.findUserByEmailIgnoreCase(EMAIL))
                .thenReturn(Optional.of(user));

        when(tokenIssuanceService.issueToken(USER_ID))
                .thenReturn(issuedToken);

        passwordResetService.requestReset("  DRIFT.USER@EXAMPLE.COM  ");

        verify(tokenIssuanceService).issueToken(USER_ID);
        verify(eventPublisher).publishEvent(new PasswordResetRequestedEvent(
                EMAIL,
                "Driftify",
                RAW_TOKEN,
                NOW.plusMinutes(30)
        ));
    }

    @Test
    void shouldSilentlyAcceptUnknownPasswordResetAddress() {
        when(userRepository.findUserByEmailIgnoreCase(EMAIL))
                .thenReturn(Optional.empty());

        passwordResetService.requestReset(EMAIL);

        verifyNoInteractions(tokenIssuanceService, eventPublisher);
    }

    @Test
    void shouldSilentlyAcceptUnverifiedAccountPasswordReset() {
        User user = createUser();
        user.setEmailVerified(false);

        when(userRepository.findUserByEmailIgnoreCase(EMAIL))
                .thenReturn(Optional.of(user));

        passwordResetService.requestReset(EMAIL);

        verifyNoInteractions(tokenIssuanceService, eventPublisher);
    }

    @Test
    void shouldResetPasswordConsumeTokenAndRevokeSessions() {
        User user = createUser();
        user.setFailedLoginAttempts(5);
        user.setLockedUntil(NOW.plusMinutes(15));

        PasswordResetToken resetToken = createToken(user, NOW.plusMinutes(30));
        PasswordResetConfirmRequest request = createRequest(NEW_PASSWORD);

        when(tokenHasher.hash(RAW_TOKEN))
                .thenReturn(TOKEN_HASH);

        when(passwordResetTokenRepository.findUserIdByTokenHash(TOKEN_HASH))
                .thenReturn(Optional.of(USER_ID));

        when(userRepository.findByIdForUpdate(USER_ID))
                .thenReturn(Optional.of(user));

        when(passwordResetTokenRepository.findByTokenHashForUpdate(TOKEN_HASH))
                .thenReturn(Optional.of(resetToken));

        when(passwordEncoder.matches(NEW_PASSWORD, CURRENT_PASSWORD_HASH))
                .thenReturn(false);

        when(passwordEncoder.encode(NEW_PASSWORD))
                .thenReturn(NEW_PASSWORD_HASH);

        passwordResetService.resetPassword(request);

        assertAll(
                () -> assertEquals(NEW_PASSWORD_HASH, user.getPassword()),
                () -> assertEquals(0, user.getFailedLoginAttempts()),
                () -> assertNull(user.getLockedUntil()),
                () -> assertEquals(NOW, resetToken.getUsedAt())
        );

        InOrder operationOrder = inOrder(
                userRepository,
                passwordResetTokenRepository,
                refreshTokenRepository
        );

        operationOrder.verify(userRepository).findByIdForUpdate(USER_ID);
        operationOrder.verify(passwordResetTokenRepository).findByTokenHashForUpdate(TOKEN_HASH);
        operationOrder.verify(passwordResetTokenRepository).invalidateOutstandingUserTokens(USER_ID, NOW);
        operationOrder.verify(refreshTokenRepository).lockActiveUserTokens(USER_ID);
        operationOrder.verify(refreshTokenRepository).revokeActiveUserTokens(
                USER_ID,
                NOW,
                RefreshTokenRevocationReason.PASSWORD_CHANGED
        );
    }

    @Test
    void shouldRejectMismatchedPasswordConfirmationBeforeTokenLookup() {
        PasswordResetConfirmRequest request = createRequest("DifferentPassword1!");

        assertThrows(
                NewPasswordDoesNotMatchException.class,
                () -> passwordResetService.resetPassword(request)
        );

        verifyNoInteractions(
                tokenHasher,
                passwordResetTokenRepository,
                userRepository,
                passwordEncoder,
                refreshTokenRepository
        );
    }

    @Test
    void shouldRejectExpiredPasswordResetToken() {
        User user = createUser();
        PasswordResetToken resetToken = createToken(user, NOW);
        PasswordResetConfirmRequest request = createRequest(NEW_PASSWORD);

        prepareTokenLookup(user, resetToken);

        InvalidPasswordResetTokenException exception = assertThrows(
                InvalidPasswordResetTokenException.class,
                () -> passwordResetService.resetPassword(request)
        );

        assertEquals("Invalid or expired password reset token", exception.getMessage());
        assertEquals(CURRENT_PASSWORD_HASH, user.getPassword());

        verifyNoInteractions(passwordEncoder, refreshTokenRepository);
    }

    @Test
    void shouldRejectAlreadyUsedPasswordResetToken() {
        User user = createUser();
        PasswordResetToken resetToken = createToken(user, NOW.plusMinutes(30));
        resetToken.setUsedAt(NOW.minusMinutes(1));

        PasswordResetConfirmRequest request = createRequest(NEW_PASSWORD);

        prepareTokenLookup(user, resetToken);

        assertThrows(
                InvalidPasswordResetTokenException.class,
                () -> passwordResetService.resetPassword(request)
        );

        verifyNoInteractions(passwordEncoder, refreshTokenRepository);
    }

    private void prepareTokenLookup(User user, PasswordResetToken resetToken) {
        when(tokenHasher.hash(RAW_TOKEN))
                .thenReturn(TOKEN_HASH);

        when(passwordResetTokenRepository.findUserIdByTokenHash(TOKEN_HASH))
                .thenReturn(Optional.of(USER_ID));

        when(userRepository.findByIdForUpdate(USER_ID))
                .thenReturn(Optional.of(user));

        when(passwordResetTokenRepository.findByTokenHashForUpdate(TOKEN_HASH))
                .thenReturn(Optional.of(resetToken));
    }

    private User createUser() {
        return User.builder()
                .id(USER_ID)
                .firstName("Driftify")
                .email(EMAIL)
                .isEmailVerified(true)
                .password(CURRENT_PASSWORD_HASH)
                .build();
    }

    private PasswordResetToken createToken(User user, LocalDateTime expiresAt) {
        return PasswordResetToken.builder()
                .user(user)
                .tokenHash(TOKEN_HASH)
                .createdAt(NOW.minusMinutes(5))
                .expiresAt(expiresAt)
                .build();
    }

    private PasswordResetConfirmRequest createRequest(String passwordConfirmation) {
        PasswordResetConfirmRequest request = new PasswordResetConfirmRequest();
        request.setToken(RAW_TOKEN);
        request.setNewPassword(NEW_PASSWORD);
        request.setConfirmNewPassword(passwordConfirmation);

        return request;
    }
}
