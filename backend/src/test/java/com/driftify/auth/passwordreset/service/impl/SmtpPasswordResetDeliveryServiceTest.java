package com.driftify.auth.passwordreset.service.impl;

import com.driftify.auth.passwordreset.config.PasswordResetProperties;
import com.driftify.auth.exception.EmailDeliveryException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.mail.MailSendException;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;

import java.net.URI;
import java.time.Duration;
import java.time.LocalDateTime;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.verify;

@ExtendWith(MockitoExtension.class)
class SmtpPasswordResetDeliveryServiceTest {

    private static final String RECIPIENT_EMAIL = "drift.user@example.com";
    private static final String RECIPIENT_NAME = "Driftify";
    private static final String RAW_TOKEN = "raw token/+";
    private static final LocalDateTime EXPIRES_AT = LocalDateTime.of(2027, 1, 1, 12, 0);

    @Mock
    private JavaMailSender mailSender;

    private SmtpPasswordResetDeliveryService deliveryService;

    @BeforeEach
    void setUp() {
        PasswordResetProperties properties = new PasswordResetProperties(
                Duration.ofMinutes(30),
                URI.create("http://localhost:5173/reset-password"),
                "no-reply@driftify.test"
        );

        deliveryService = new SmtpPasswordResetDeliveryService(
                mailSender,
                properties
        );
    }

    @Test
    void shouldBuildAndSendPasswordResetMessage() {
        deliveryService.sendPasswordResetEmail(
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
                () -> assertEquals("Reset your Driftify password", message.getSubject()),
                () -> assertNotNull(message.getText()),
                () -> assertTrue(message.getText().contains("Hello " + RECIPIENT_NAME)),
                () -> assertTrue(message.getText().contains(
                        "http://localhost:5173/reset-password?token=raw%20token/+"
                )),
                () -> assertTrue(message.getText().contains(EXPIRES_AT.toString()))
        );
    }

    @Test
    void shouldWrapPasswordResetMailDeliveryFailure() {
        MailSendException deliveryFailure = new MailSendException("SMTP unavailable");

        doThrow(deliveryFailure)
                .when(mailSender)
                .send(any(SimpleMailMessage.class));

        EmailDeliveryException exception = assertThrows(
                EmailDeliveryException.class,
                () -> deliveryService.sendPasswordResetEmail(
                        RECIPIENT_EMAIL,
                        RECIPIENT_NAME,
                        RAW_TOKEN,
                        EXPIRES_AT
                )
        );

        assertAll(
                () -> assertEquals("Failed to deliver password reset message", exception.getMessage()),
                () -> assertSame(deliveryFailure, exception.getCause())
        );
    }
}
