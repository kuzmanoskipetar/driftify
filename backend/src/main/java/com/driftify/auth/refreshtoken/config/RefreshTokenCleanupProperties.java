package com.driftify.auth.refreshtoken.config;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

import java.time.Duration;

@Validated
@ConfigurationProperties(prefix = "application.security.refresh-token.cleanup")
public record RefreshTokenCleanupProperties(
        @NotNull
        Duration checkInterval,

        @NotNull
        Duration retentionPeriod,

        @Min(
                value = 1,
                message = "Refresh token cleanup batch size must be at least one"
        )
        int batchSize
) {

    public RefreshTokenCleanupProperties {
        if (checkInterval != null && (checkInterval.isZero() || checkInterval.isNegative())) {
            throw new IllegalArgumentException("Refresh token cleanup interval must be greater than zero");
        }

        if (retentionPeriod != null && retentionPeriod.isNegative()) {
            throw new IllegalArgumentException("Refresh token retention period must not be negative");
        }
    }
}
