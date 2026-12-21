package com.driftify.auth.refreshtoken.config;

import jakarta.validation.constraints.NotNull;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

import java.time.Duration;

@Validated
@ConfigurationProperties(prefix = "application.security.refresh-token")
public record RefreshTokenProperties(
        @NotNull
        Duration expiration
) {

    public RefreshTokenProperties {
        if (expiration != null && (expiration.isZero() || expiration.isNegative())) {
            throw new IllegalArgumentException("Refresh token expiration must be greater than zero");
        }
    }
}
