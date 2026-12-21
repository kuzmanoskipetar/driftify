package com.driftify.auth.passwordreset.service;

import com.driftify.auth.exception.EmailDeliveryException;
import com.driftify.auth.passwordreset.service.PasswordResetDeliveryService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

@Slf4j
@Component
@RequiredArgsConstructor
public class PasswordResetRequestedEventListener {

    private final PasswordResetDeliveryService deliveryService;

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void handle(PasswordResetRequestedEvent event) {
        try {
            deliveryService.sendPasswordResetEmail(
                    event.recipientEmail(),
                    event.recipientName(),
                    event.rawToken(),
                    event.expiresAt()
            );
        } catch (EmailDeliveryException exception) {
            log.error(
                    "Failed to deliver password reset message to {}",
                    event.recipientEmail(),
                    exception
            );
        }
    }
}
