package com.driftify.auth.passwordreset.service;

import java.time.LocalDateTime;

public record IssuedPasswordResetToken(
        String value,
        LocalDateTime expiresAt
) {}
