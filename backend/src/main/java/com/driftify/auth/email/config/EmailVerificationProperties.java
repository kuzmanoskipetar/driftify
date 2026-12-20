package com.driftify.auth.email.config;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

import java.net.URI;
import java.time.Duration;

@Validated
@ConfigurationProperties(prefix = "application.security.email-verification")
public record EmailVerificationProperties(
        @NotNull
        Duration expiration,

        @NotNull
        URI verificationUrl,

        @NotBlank
        String sender
) {

    public EmailVerificationProperties {
        if (expiration != null && (expiration.isZero() || expiration.isNegative())) {
            throw new IllegalArgumentException("Email verification token expiration must be greater than zero");
        }
    }
}
