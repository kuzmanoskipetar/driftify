package com.driftify.service.auth;

import java.time.LocalDateTime;

public record IssuedEmailVerificationToken(
        String value,
        LocalDateTime expiresAt
) {
}
