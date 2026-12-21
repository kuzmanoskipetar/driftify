package com.driftify.auth.login.service.impl;

import com.driftify.auth.login.LoginProtectionProperties;
import com.driftify.user.model.User;
import com.driftify.user.repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class LoginAttemptServiceImplTest {

    private static final Long USER_ID = 1L;
    private static final String USERNAME = "drift_user";
    private static final LocalDateTime NOW = LocalDateTime.of(2026, 12, 3, 12, 0);

    @Mock
    private UserRepository userRepository;

    private LoginAttemptServiceImpl loginAttemptService;

    @BeforeEach
    void setUp() {
        LoginProtectionProperties properties = new LoginProtectionProperties(
                5,
                Duration.ofMinutes(15)
        );

        Clock clock = Clock.fixed(
                Instant.parse("2026-12-03T12:00:00Z"),
                ZoneOffset.UTC
        );

        loginAttemptService = new LoginAttemptServiceImpl(
                userRepository,
                properties,
                clock
        );
    }

    @Test
    void shouldRecordFailedAttemptWithoutLockingAccountBelowMaximum() {
        User user = createUser(3, null);

        when(userRepository.findByUsernameIgnoreCaseForUpdate(USERNAME))
                .thenReturn(Optional.of(user));

        boolean accountLocked = loginAttemptService.recordFailedAttemptAndCheckLocked(USERNAME);

        assertAll(
                () -> assertFalse(accountLocked),
                () -> assertEquals(4, user.getFailedLoginAttempts()),
                () -> assertNull(user.getLockedUntil())
        );
    }

    @Test
    void shouldLockAccountWhenMaximumFailedAttemptsIsReached() {
        User user = createUser(4, null);

        when(userRepository.findByUsernameIgnoreCaseForUpdate(USERNAME))
                .thenReturn(Optional.of(user));

        boolean accountLocked = loginAttemptService.recordFailedAttemptAndCheckLocked(USERNAME);

        assertAll(
                () -> assertTrue(accountLocked),
                () -> assertEquals(5, user.getFailedLoginAttempts()),
                () -> assertEquals(NOW.plusMinutes(15), user.getLockedUntil()),
                () -> assertFalse(user.isAccountNonLocked())
        );
    }

    @Test
    void shouldNotCreateAttemptStateForUnknownUsername() {
        when(userRepository.findByUsernameIgnoreCaseForUpdate(USERNAME))
                .thenReturn(Optional.empty());

        boolean accountLocked = loginAttemptService.recordFailedAttemptAndCheckLocked(USERNAME);

        assertFalse(accountLocked);
    }

    @Test
    void shouldAutomaticallyUnlockAccountAfterLockDuration() {
        User user = createUser(5, NOW.minusSeconds(1));

        when(userRepository.findByUsernameIgnoreCaseForUpdate(USERNAME))
                .thenReturn(Optional.of(user));

        loginAttemptService.unlockIfLockExpired(USERNAME);

        assertAll(
                () -> assertEquals(0, user.getFailedLoginAttempts()),
                () -> assertNull(user.getLockedUntil()),
                () -> assertTrue(user.isAccountNonLocked())
        );
    }

    @Test
    void shouldKeepAccountLockedBeforeLockDurationExpires() {
        LocalDateTime lockedUntil = NOW.plusMinutes(1);
        User user = createUser(5, lockedUntil);

        when(userRepository.findByUsernameIgnoreCaseForUpdate(USERNAME))
                .thenReturn(Optional.of(user));

        loginAttemptService.unlockIfLockExpired(USERNAME);

        assertAll(
                () -> assertEquals(5, user.getFailedLoginAttempts()),
                () -> assertEquals(lockedUntil, user.getLockedUntil()),
                () -> assertFalse(user.isAccountNonLocked())
        );
    }

    @Test
    void shouldResetFailedAttemptsAfterSuccessfulAuthentication() {
        User user = createUser(2, null);

        when(userRepository.findByIdForUpdate(USER_ID))
                .thenReturn(Optional.of(user));

        loginAttemptService.resetFailedAttemptsAfterSuccessfulAuthentication(USER_ID);

        assertAll(
                () -> assertEquals(0, user.getFailedLoginAttempts()),
                () -> assertNull(user.getLockedUntil())
        );
    }

    @Test
    void shouldIgnoreMissingUserWhenResettingAttempts() {
        when(userRepository.findByIdForUpdate(USER_ID))
                .thenReturn(Optional.empty());

        assertDoesNotThrow(() ->
                loginAttemptService.resetFailedAttemptsAfterSuccessfulAuthentication(USER_ID)
        );
    }

    private User createUser(int failedAttempts, LocalDateTime lockedUntil) {
        return User.builder()
                .id(USER_ID)
                .username(USERNAME)
                .failedLoginAttempts(failedAttempts)
                .lockedUntil(lockedUntil)
                .build();
    }
}
