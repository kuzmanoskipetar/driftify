package com.driftify.auth.tokenmaintenance.service;

public record OneTimeTokenCleanupResult(
        int emailVerificationTokenCount,
        int passwordResetTokenCount
) {

    public int totalDeletedTokenCount() {
        return emailVerificationTokenCount + passwordResetTokenCount;
    }
}
