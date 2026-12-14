package com.driftify.service.auth;

import java.time.LocalDateTime;

public record PasswordResetRequestedEvent(
        String recipientEmail,
        String recipientName,
        String rawToken,
        LocalDateTime expiresAt
) {}
