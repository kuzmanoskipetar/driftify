package com.driftify.auth.refreshtoken.service;

import java.time.LocalDateTime;

public record IssuedRefreshToken(
        String value,
        LocalDateTime expiresAt
) {
}
