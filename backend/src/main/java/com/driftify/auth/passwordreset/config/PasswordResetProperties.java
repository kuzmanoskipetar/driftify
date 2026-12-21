package com.driftify.auth.passwordreset.config;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

import java.net.URI;
import java.time.Duration;

@Validated
@ConfigurationProperties(prefix = "application.security.password-reset")
public record PasswordResetProperties(
        @NotNull
        Duration expiration,

        @NotNull
        URI resetUrl,

        @NotBlank
        String sender
) {

    public PasswordResetProperties {
        if (expiration != null && (expiration.isZero() || expiration.isNegative())) {
            throw new IllegalArgumentException("Password reset token expiration must be greater than zero");
        }
    }
}
