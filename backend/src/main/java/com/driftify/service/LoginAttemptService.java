package com.driftify.service;

public interface LoginAttemptService {

    void unlockIfLockExpired(String username);

    boolean recordFailedAttemptAndCheckLocked(String username);

    void resetFailedAttemptsAfterSuccessfulAuthentication(Long userId);
}
