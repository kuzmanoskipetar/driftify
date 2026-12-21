package com.driftify.auth.passwordreset.service;

import java.time.LocalDateTime;

public interface PasswordResetDeliveryService {

    void sendPasswordResetEmail(
            String recipientEmail,
            String recipientName,
            String rawToken,
            LocalDateTime expiresAt
    );
}
