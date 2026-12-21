package com.driftify.auth.refreshtoken.service;

import com.driftify.user.model.User;

import java.util.UUID;

public record RefreshTokenRotationOutcome(
        Status status,
        User user,
        IssuedRefreshToken refreshToken,
        UUID familyId,
        int revokedTokenCount
) {

    public static RefreshTokenRotationOutcome rotated(User user, IssuedRefreshToken refreshToken) {
        return new RefreshTokenRotationOutcome(Status.ROTATED, user, refreshToken, null, 0);
    }

    public static RefreshTokenRotationOutcome invalid() {
        return new RefreshTokenRotationOutcome(Status.INVALID, null, null, null, 0);
    }

    public static RefreshTokenRotationOutcome accountDisabled() {
        return new RefreshTokenRotationOutcome(Status.ACCOUNT_DISABLED, null, null, null, 0);
    }

    public static RefreshTokenRotationOutcome reuseDetected(User user, UUID familyId, int revokedTokenCount) {
        return new RefreshTokenRotationOutcome(Status.REUSE_DETECTED, user, null, familyId, revokedTokenCount);
    }

    public enum Status {
        ROTATED,
        REUSE_DETECTED,
        ACCOUNT_DISABLED,
        INVALID
    }
}
