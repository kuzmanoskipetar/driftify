package com.driftify.auth.passwordreset.service.impl;

import com.driftify.auth.passwordreset.config.PasswordResetProperties;
import com.driftify.auth.exception.EmailDeliveryException;
import com.driftify.auth.passwordreset.service.PasswordResetDeliveryService;
import lombok.RequiredArgsConstructor;
import org.springframework.mail.MailException;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.stereotype.Service;
import org.springframework.web.util.UriComponentsBuilder;

import java.time.LocalDateTime;

@Service
@RequiredArgsConstructor
public class SmtpPasswordResetDeliveryService implements PasswordResetDeliveryService {

    private final JavaMailSender mailSender;
    private final PasswordResetProperties properties;

    @Override
    public void sendPasswordResetEmail(
            String recipientEmail,
            String recipientName,
            String rawToken,
            LocalDateTime expiresAt
    ) {
        String resetUrl = UriComponentsBuilder
                .fromUri(properties.resetUrl())
                .queryParam("token", rawToken)
                .build()
                .encode()
                .toUriString();

        SimpleMailMessage message = new SimpleMailMessage();
        message.setFrom(properties.sender());
        message.setTo(recipientEmail);
        message.setSubject("Reset your Driftify password");
        message.setText("""
                Hello %s,

                Reset your Driftify password by opening this link:
                %s

                This link expires at %s.

                If you did not request a password reset, you can ignore this email.
                """.formatted(recipientName, resetUrl, expiresAt));

        try {
            mailSender.send(message);
        } catch (MailException exception) {
            throw new EmailDeliveryException("Failed to deliver password reset message", exception);
        }
    }
}
