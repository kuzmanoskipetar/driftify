package com.driftify.auth.email.service.impl;

import com.driftify.auth.email.config.EmailVerificationProperties;
import com.driftify.auth.exception.EmailDeliveryException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.MailSendException;

import java.net.URI;
import java.time.Duration;
import java.time.LocalDateTime;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class SmtpEmailVerificationDeliveryServiceTest {

    private static final String RECIPIENT_EMAIL = "drift.user@example.com";
    private static final String RECIPIENT_NAME = "John";
    private static final String RAW_TOKEN = "raw token/+";
    private static final LocalDateTime EXPIRES_AT = LocalDateTime.of(2027, 1, 1, 12, 0);

    @Mock
    private JavaMailSender mailSender;

    private SmtpEmailVerificationDeliveryService deliveryService;

    @BeforeEach
    void setUp() {
        EmailVerificationProperties properties = new EmailVerificationProperties(
                Duration.ofHours(24),
                URI.create("http://localhost:5173/verify-email"),
                "no-reply@driftify.test"
        );

        deliveryService = new SmtpEmailVerificationDeliveryService(
                mailSender,
                properties
        );
    }

    @Test
    void shouldBuildAndSendEmailVerificationMessage() {
        deliveryService.sendVerificationEmail(
                RECIPIENT_EMAIL,
                RECIPIENT_NAME,
                RAW_TOKEN,
                EXPIRES_AT
        );

        ArgumentCaptor<SimpleMailMessage> messageCaptor =
                ArgumentCaptor.forClass(SimpleMailMessage.class);

        verify(mailSender).send(messageCaptor.capture());

        SimpleMailMessage message = messageCaptor.getValue();

        assertAll(
                () -> assertEquals("no-reply@driftify.test", message.getFrom()),
                () -> assertArrayEquals(new String[]{RECIPIENT_EMAIL}, message.getTo()),
                () -> assertEquals("Verify your Driftify email address", message.getSubject()),
                () -> assertNotNull(message.getText()),
                () -> assertTrue(message.getText().contains("Hello " + RECIPIENT_NAME)),
                () -> assertTrue(message.getText().contains(
                        "http://localhost:5173/verify-email?token=raw%20token/+"
                )),
                () -> assertTrue(message.getText().contains(EXPIRES_AT.toString()))
        );
    }

    @Test
    void shouldWrapMailDeliveryFailure() {
        MailSendException deliveryFailure = new MailSendException("SMTP unavailable");

        doThrow(deliveryFailure)
                .when(mailSender)
                .send(any(SimpleMailMessage.class));

        EmailDeliveryException exception = assertThrows(
                EmailDeliveryException.class,
                () -> deliveryService.sendVerificationEmail(
                        RECIPIENT_EMAIL,
                        RECIPIENT_NAME,
                        RAW_TOKEN,
                        EXPIRES_AT
                )
        );

        assertAll(
                () -> assertEquals(
                        "Failed to deliver email verification message",
                        exception.getMessage()
                ),
                () -> assertSame(deliveryFailure, exception.getCause())
        );
    }
}
