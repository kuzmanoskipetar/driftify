package com.driftify.auth.email.service;

import com.driftify.auth.exception.EmailDeliveryException;
import com.driftify.auth.email.service.EmailVerificationDeliveryService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

@Slf4j
@Component
@RequiredArgsConstructor
public class EmailVerificationRequestedEventListener {

    private final EmailVerificationDeliveryService deliveryService;

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void handle(EmailVerificationRequestedEvent event) {
        try {
            deliveryService.sendVerificationEmail(
                    event.recipientEmail(),
                    event.recipientName(),
                    event.rawToken(),
                    event.expiresAt()
            );
        } catch (EmailDeliveryException exception) {
            log.error(
                    "Failed to deliver email verification message to {}",
                    event.recipientEmail(),
                    exception
            );
        }
    }
}
