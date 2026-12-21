package com.driftify.auth.login.service.impl;

import com.driftify.auth.login.LoginProtectionProperties;
import com.driftify.user.model.User;
import com.driftify.user.repository.UserRepository;
import com.driftify.auth.login.service.LoginAttemptService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.LocalDateTime;

@Service
@Slf4j
@RequiredArgsConstructor
public class LoginAttemptServiceImpl implements LoginAttemptService {

    private final UserRepository userRepository;
    private final LoginProtectionProperties loginProtectionProperties;
    private final Clock clock;

    @Override
    @Transactional
    public void unlockIfLockExpired(String username) {
        User user = userRepository
                .findByUsernameIgnoreCaseForUpdate(username)
                .orElse(null);

        if (user == null || user.getLockedUntil() == null) {
            return;
        }

        LocalDateTime now = LocalDateTime.now(clock);

        if (!user.getLockedUntil().isAfter(now)) {
            resetLoginProtection(user);
        }
    }

    @Override
    @Transactional
    public boolean recordFailedAttemptAndCheckLocked(String username) {
        User user = userRepository
                .findByUsernameIgnoreCaseForUpdate(username)
                .orElse(null);

        if (user == null) {
            return false;
        }

        LocalDateTime now = LocalDateTime.now(clock);

        if (user.getLockedUntil() != null && user.getLockedUntil().isAfter(now)) {
            return true;
        }

        int failedAttempts = user.getFailedLoginAttempts() + 1;
        user.setFailedLoginAttempts(failedAttempts);

        if (failedAttempts < loginProtectionProperties.maxFailedAttempts()) {
            return false;
        }

        user.setLockedUntil(now.plus(loginProtectionProperties.lockDuration()));

        log.warn(
                "Account temporarily locked after {} failed login attempts: userId={}, lockedUntil={}",
                loginProtectionProperties.maxFailedAttempts(),
                user.getId(),
                user.getLockedUntil()
        );

        return true;
    }

    @Override
    @Transactional
    public void resetFailedAttemptsAfterSuccessfulAuthentication(Long userId) {
        User user = userRepository.findByIdForUpdate(userId)
                .orElse(null);

        if (user == null || (user.getFailedLoginAttempts() == 0 && user.getLockedUntil() == null)) {
            return;
        }

        resetLoginProtection(user);
    }

    private void resetLoginProtection(User user) {
        user.setFailedLoginAttempts(0);
        user.setLockedUntil(null);
    }
}
