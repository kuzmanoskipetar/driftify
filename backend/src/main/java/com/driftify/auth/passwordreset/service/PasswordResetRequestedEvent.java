package com.driftify.auth.passwordreset.service;

import java.time.LocalDateTime;

public record PasswordResetRequestedEvent(
        String recipientEmail,
        String recipientName,
        String rawToken,
        LocalDateTime expiresAt
) {}
