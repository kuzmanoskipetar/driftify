package com.driftify.auth.passwordreset.service;

import com.driftify.auth.exception.EmailDeliveryException;
import com.driftify.auth.passwordreset.service.PasswordResetDeliveryService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.mail.MailSendException;

import java.time.LocalDateTime;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.verify;

@ExtendWith(MockitoExtension.class)
class PasswordResetRequestedEventListenerTest {

    private static final String RECIPIENT_EMAIL = "drift.user@example.com";
    private static final String RECIPIENT_NAME = "Driftify";
    private static final String RAW_TOKEN = "raw-password-reset-token";
    private static final LocalDateTime EXPIRES_AT = LocalDateTime.of(2027, 1, 1, 12, 0);

    @Mock
    private PasswordResetDeliveryService deliveryService;

    private PasswordResetRequestedEventListener eventListener;
    private PasswordResetRequestedEvent event;

    @BeforeEach
    void setUp() {
        eventListener = new PasswordResetRequestedEventListener(deliveryService);
        event = new PasswordResetRequestedEvent(
                RECIPIENT_EMAIL,
                RECIPIENT_NAME,
                RAW_TOKEN,
                EXPIRES_AT
        );
    }

    @Test
    void shouldDeliverPasswordResetMessage() {
        eventListener.handle(event);

        verify(deliveryService).sendPasswordResetEmail(
                RECIPIENT_EMAIL,
                RECIPIENT_NAME,
                RAW_TOKEN,
                EXPIRES_AT
        );
    }

    @Test
    void shouldNotFailCommittedResetRequestWhenEmailDeliveryFails() {
        doThrow(new EmailDeliveryException(
                "Failed to deliver password reset message",
                new MailSendException("SMTP unavailable")
        )).when(deliveryService).sendPasswordResetEmail(
                RECIPIENT_EMAIL,
                RECIPIENT_NAME,
                RAW_TOKEN,
                EXPIRES_AT
        );

        assertDoesNotThrow(() -> eventListener.handle(event));
    }
}
