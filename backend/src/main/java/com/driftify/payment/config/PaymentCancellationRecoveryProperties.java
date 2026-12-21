package com.driftify.payment.config;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

import java.time.Duration;

@Validated
@ConfigurationProperties(prefix = "application.payment.cancellation-recovery")
public record PaymentCancellationRecoveryProperties(
        @NotNull Duration checkInterval,
        @NotNull Duration retryDelay,
        @Min(
                value = 1,
                message = "Payment cancellation recovery batch size must be at least one"
        )
        int batchSize
) {

    public PaymentCancellationRecoveryProperties {
        validatePositive(checkInterval, "Payment cancellation recovery check interval must be greater than zero");
        validatePositive(retryDelay, "Payment cancellation recovery retry delay must be greater than zero");
    }

    private static void validatePositive(Duration duration, String message) {
        if (duration != null && (duration.isZero() || duration.isNegative())) {
            throw new IllegalArgumentException(message);
        }
    }
}
