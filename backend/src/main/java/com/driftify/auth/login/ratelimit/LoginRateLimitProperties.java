package com.driftify.auth.login.ratelimit;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

import java.time.Duration;

@Validated
@ConfigurationProperties(prefix = "application.security.login-rate-limit")
public record LoginRateLimitProperties(
        @Min(value = 1, message = "Maximum login requests must be at least one")
        int maxRequests,

        @NotNull(message = "Login rate-limit window is required")
        Duration window,

        @Min(value = 1, message = "Maximum tracked login addresses must be at least one")
        long maxTrackedAddresses
) {

    public LoginRateLimitProperties {
        if (window != null && (window.isZero() || window.isNegative())) {
            throw new IllegalArgumentException("Login rate-limit window must be greater than zero");
        }
    }
}
