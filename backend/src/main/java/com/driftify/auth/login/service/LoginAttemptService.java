package com.driftify.auth.login.service;

public interface LoginAttemptService {

    void unlockIfLockExpired(String username);

    boolean recordFailedAttemptAndCheckLocked(String username);

    void resetFailedAttemptsAfterSuccessfulAuthentication(Long userId);
}
