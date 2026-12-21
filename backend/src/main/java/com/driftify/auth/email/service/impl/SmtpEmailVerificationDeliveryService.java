package com.driftify.auth.email.service.impl;

import com.driftify.auth.email.config.EmailVerificationProperties;
import com.driftify.auth.exception.EmailDeliveryException;
import com.driftify.auth.email.service.EmailVerificationDeliveryService;
import lombok.RequiredArgsConstructor;
import org.springframework.mail.MailException;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.stereotype.Service;
import org.springframework.web.util.UriComponentsBuilder;

import java.time.LocalDateTime;

@Service
@RequiredArgsConstructor
public class SmtpEmailVerificationDeliveryService implements EmailVerificationDeliveryService {

    private final JavaMailSender mailSender;
    private final EmailVerificationProperties properties;

    @Override
    public void sendVerificationEmail(
            String recipientEmail,
            String recipientName,
            String rawToken,
            LocalDateTime expiresAt
    ) {
        String verificationUrl = UriComponentsBuilder
                .fromUri(properties.verificationUrl())
                .queryParam("token", rawToken)
                .build()
                .encode()
                .toUriString();

        SimpleMailMessage message = new SimpleMailMessage();
        message.setFrom(properties.sender());
        message.setTo(recipientEmail);
        message.setSubject("Verify your Driftify email address");
        message.setText("""
                Hello %s,

                Verify your Driftify email address by opening this link:
                %s

                This link expires at %s.

                If you did not create a Driftify account, you can ignore this email.
                """.formatted(recipientName, verificationUrl, expiresAt));

        try {
            mailSender.send(message);
        } catch (MailException exception) {
            throw new EmailDeliveryException("Failed to deliver email verification message", exception);
        }
    }
}
