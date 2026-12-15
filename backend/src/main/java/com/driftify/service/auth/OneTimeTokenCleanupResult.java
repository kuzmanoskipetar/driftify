package com.driftify.service.auth;

public record OneTimeTokenCleanupResult(
        int emailVerificationTokenCount,
        int passwordResetTokenCount
) {

    public int totalDeletedTokenCount() {
        return emailVerificationTokenCount + passwordResetTokenCount;
    }
}
