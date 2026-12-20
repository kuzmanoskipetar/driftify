package com.driftify.auth.email.service;

import java.time.LocalDateTime;

public record IssuedEmailVerificationToken(
        String value,
        LocalDateTime expiresAt
) {
}
