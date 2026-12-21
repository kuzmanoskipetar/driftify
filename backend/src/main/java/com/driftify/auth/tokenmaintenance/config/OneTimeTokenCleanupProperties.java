package com.driftify.auth.tokenmaintenance.config;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

import java.time.Duration;

@Validated
@ConfigurationProperties(prefix = "application.security.one-time-token.cleanup")
public record OneTimeTokenCleanupProperties(
        @NotNull
        Duration checkInterval,

        @NotNull
        Duration retentionPeriod,

        @Min(
                value = 1,
                message = "One-time token cleanup batch size must be at least one"
        )
        int batchSize
) {

    public OneTimeTokenCleanupProperties {
        if (checkInterval != null && (checkInterval.isZero() || checkInterval.isNegative())) {
            throw new IllegalArgumentException("One-time token cleanup interval must be greater than zero");
        }

        if (retentionPeriod != null && retentionPeriod.isNegative()) {
            throw new IllegalArgumentException("One-time token retention period must not be negative");
        }
    }
}
