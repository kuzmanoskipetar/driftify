package com.driftify.auth.refreshtoken.model.enumeration;

public enum RefreshTokenRevocationReason {
    ROTATED,
    LOGOUT,
    REUSE_DETECTED,
    PASSWORD_CHANGED
}
