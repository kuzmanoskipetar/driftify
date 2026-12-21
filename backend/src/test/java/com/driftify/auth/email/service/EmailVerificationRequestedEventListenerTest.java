package com.driftify.auth.email.service;

import com.driftify.auth.exception.EmailDeliveryException;
import com.driftify.auth.email.service.EmailVerificationDeliveryService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.mail.MailSendException;

import java.time.LocalDateTime;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class EmailVerificationRequestedEventListenerTest {

    private static final String RECIPIENT_EMAIL = "drift.user@example.com";
    private static final String RECIPIENT_NAME = "John";
    private static final String RAW_TOKEN = "raw-email-verification-token";
    private static final LocalDateTime EXPIRES_AT = LocalDateTime.of(2027, 1, 1, 12, 0);

    @Mock
    private EmailVerificationDeliveryService deliveryService;

    private EmailVerificationRequestedEventListener eventListener;
    private EmailVerificationRequestedEvent event;

    @BeforeEach
    void setUp() {
        eventListener = new EmailVerificationRequestedEventListener(deliveryService);
        event = new EmailVerificationRequestedEvent(
                RECIPIENT_EMAIL,
                RECIPIENT_NAME,
                RAW_TOKEN,
                EXPIRES_AT
        );
    }

    @Test
    void shouldDeliverEmailVerificationMessage() {
        eventListener.handle(event);

        verify(deliveryService).sendVerificationEmail(
                RECIPIENT_EMAIL,
                RECIPIENT_NAME,
                RAW_TOKEN,
                EXPIRES_AT
        );
    }

    @Test
    void shouldNotFailCommittedRegistrationWhenEmailDeliveryFails() {
        doThrow(new EmailDeliveryException(
                "Failed to deliver email verification message",
                new MailSendException("SMTP unavailable")
        )).when(deliveryService).sendVerificationEmail(
                RECIPIENT_EMAIL,
                RECIPIENT_NAME,
                RAW_TOKEN,
                EXPIRES_AT
        );

        assertDoesNotThrow(() -> eventListener.handle(event));
    }
}
