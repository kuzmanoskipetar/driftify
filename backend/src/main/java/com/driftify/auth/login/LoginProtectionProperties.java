package com.driftify.auth.login;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

import java.time.Duration;

@Validated
@ConfigurationProperties(prefix = "application.security.login-protection")
public record LoginProtectionProperties(
        @Min(value = 1, message = "Maximum login attempts must be at least one")
        int maxFailedAttempts,

        @NotNull(message = "Account lock duration is required")
        Duration lockDuration
) {

    public LoginProtectionProperties {
        if (lockDuration != null && (lockDuration.isZero() || lockDuration.isNegative())) {
            throw new IllegalArgumentException("Account lock duration must be greater than zero");
        }
    }
}
