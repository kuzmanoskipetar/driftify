package com.driftify.auth.service;

public interface LoginAttemptService {

    void unlockIfLockExpired(String username);

    boolean recordFailedAttemptAndCheckLocked(String username);

    void resetFailedAttemptsAfterSuccessfulAuthentication(Long userId);
}
