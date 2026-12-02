package com.driftify.service.auth;

import java.time.LocalDateTime;

public record IssuedRefreshToken(
        String value,
        LocalDateTime expiresAt
) {
}
