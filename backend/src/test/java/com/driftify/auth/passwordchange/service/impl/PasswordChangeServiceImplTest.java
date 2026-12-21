package com.driftify.auth.passwordchange.service.impl;

import com.driftify.auth.passwordchange.exception.IncorrectCurrentPasswordException;
import com.driftify.exception.InvalidOperationException;
import com.driftify.auth.exception.NewPasswordDoesNotMatchException;
import com.driftify.user.exception.UserNotFoundException;
import com.driftify.user.model.User;
import com.driftify.auth.passwordchange.dto.PasswordChangeRequest;
import com.driftify.auth.refreshtoken.model.enumeration.RefreshTokenRevocationReason;
import com.driftify.auth.refreshtoken.repository.RefreshTokenRepository;
import com.driftify.user.repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InOrder;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class PasswordChangeServiceImplTest {

    private static final Long USER_ID = 1L;
    private static final String CURRENT_PASSWORD = "current-password";
    private static final String NEW_PASSWORD = "new-password";
    private static final String ENCODED_CURRENT_PASSWORD = "encoded-current-password";
    private static final String ENCODED_NEW_PASSWORD = "encoded-new-password";
    private static final LocalDateTime NOW = LocalDateTime.of(2026, 12, 3, 12, 0);

    @Mock
    private UserRepository userRepository;

    @Mock
    private RefreshTokenRepository refreshTokenRepository;

    @Mock
    private PasswordEncoder passwordEncoder;

    private PasswordChangeServiceImpl passwordChangeService;

    @BeforeEach
    void setUp() {
        Clock clock = Clock.fixed(
                Instant.parse("2026-12-03T12:00:00Z"),
                ZoneOffset.UTC
        );

        passwordChangeService = new PasswordChangeServiceImpl(
                userRepository,
                refreshTokenRepository,
                passwordEncoder,
                clock
        );
    }

    @Test
    void shouldChangePasswordAndRevokeAllActiveRefreshSessions() {
        User user = createUser();
        PasswordChangeRequest request = createRequest(NEW_PASSWORD);

        when(userRepository.findByIdForUpdate(USER_ID))
                .thenReturn(Optional.of(user));

        when(passwordEncoder.matches(CURRENT_PASSWORD, ENCODED_CURRENT_PASSWORD))
                .thenReturn(true);

        when(passwordEncoder.matches(NEW_PASSWORD, ENCODED_CURRENT_PASSWORD))
                .thenReturn(false);

        when(passwordEncoder.encode(NEW_PASSWORD))
                .thenReturn(ENCODED_NEW_PASSWORD);

        passwordChangeService.changePassword(USER_ID, request);

        assertEquals(ENCODED_NEW_PASSWORD, user.getPassword());

        InOrder operationOrder = inOrder(
                userRepository,
                refreshTokenRepository
        );

        operationOrder.verify(userRepository).findByIdForUpdate(USER_ID);
        operationOrder.verify(refreshTokenRepository).lockActiveUserTokens(USER_ID);
        operationOrder.verify(refreshTokenRepository).revokeActiveUserTokens(
                USER_ID,
                NOW,
                RefreshTokenRevocationReason.PASSWORD_CHANGED
        );
    }

    @Test
    void shouldRejectIncorrectCurrentPassword() {
        User user = createUser();
        PasswordChangeRequest request = createRequest(NEW_PASSWORD);

        when(userRepository.findByIdForUpdate(USER_ID))
                .thenReturn(Optional.of(user));

        when(passwordEncoder.matches(CURRENT_PASSWORD, ENCODED_CURRENT_PASSWORD))
                .thenReturn(false);

        assertThrows(
                IncorrectCurrentPasswordException.class,
                () -> passwordChangeService.changePassword(USER_ID, request)
        );

        assertEquals(ENCODED_CURRENT_PASSWORD, user.getPassword());
        verifyNoInteractions(refreshTokenRepository);
        verify(passwordEncoder, never()).encode(anyString());
    }

    @Test
    void shouldRejectMismatchedPasswordConfirmation() {
        User user = createUser();
        PasswordChangeRequest request = createRequest("different-password");

        when(userRepository.findByIdForUpdate(USER_ID))
                .thenReturn(Optional.of(user));

        when(passwordEncoder.matches(CURRENT_PASSWORD, ENCODED_CURRENT_PASSWORD))
                .thenReturn(true);

        assertThrows(
                NewPasswordDoesNotMatchException.class,
                () -> passwordChangeService.changePassword(USER_ID, request)
        );

        assertEquals(ENCODED_CURRENT_PASSWORD, user.getPassword());
        verifyNoInteractions(refreshTokenRepository);
        verify(passwordEncoder, never()).encode(anyString());
    }

    @Test
    void shouldRejectCurrentPasswordAsNewPassword() {
        User user = createUser();
        PasswordChangeRequest request = createRequest(NEW_PASSWORD);

        when(userRepository.findByIdForUpdate(USER_ID))
                .thenReturn(Optional.of(user));

        when(passwordEncoder.matches(CURRENT_PASSWORD, ENCODED_CURRENT_PASSWORD))
                .thenReturn(true);

        when(passwordEncoder.matches(NEW_PASSWORD, ENCODED_CURRENT_PASSWORD))
                .thenReturn(true);

        assertThrows(
                InvalidOperationException.class,
                () -> passwordChangeService.changePassword(USER_ID, request)
        );

        assertEquals(ENCODED_CURRENT_PASSWORD, user.getPassword());
        verifyNoInteractions(refreshTokenRepository);
        verify(passwordEncoder, never()).encode(anyString());
    }

    @Test
    void shouldRejectPasswordChangeWhenUserDoesNotExist() {
        PasswordChangeRequest request = createRequest(NEW_PASSWORD);

        when(userRepository.findByIdForUpdate(USER_ID))
                .thenReturn(Optional.empty());

        assertThrows(
                UserNotFoundException.class,
                () -> passwordChangeService.changePassword(USER_ID, request)
        );

        verifyNoInteractions(passwordEncoder, refreshTokenRepository);
    }

    private User createUser() {
        return User.builder()
                .id(USER_ID)
                .password(ENCODED_CURRENT_PASSWORD)
                .build();
    }

    private PasswordChangeRequest createRequest(String passwordConfirmation) {
        PasswordChangeRequest request = new PasswordChangeRequest();
        request.setCurrentPassword(CURRENT_PASSWORD);
        request.setNewPassword(NEW_PASSWORD);
        request.setConfirmNewPassword(passwordConfirmation);

        return request;
    }
}
