package com.driftify.service.auth;

import java.time.LocalDateTime;

public record IssuedPasswordResetToken(
        String value,
        LocalDateTime expiresAt
) {}
