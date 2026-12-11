package com.driftify.service;

import java.time.LocalDateTime;

public interface EmailVerificationDeliveryService {

    void sendVerificationEmail(
            String recipientEmail,
            String recipientName,
            String rawToken,
            LocalDateTime expiresAt
    );
}
