package com.driftify.auth.email.service;

import java.time.LocalDateTime;

public record EmailVerificationRequestedEvent(
        String recipientEmail,
        String recipientName,
        String rawToken,
        LocalDateTime expiresAt
) {}
