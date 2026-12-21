package com.driftify.payment.config;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

import java.time.Duration;

@Validated
@ConfigurationProperties(prefix = "application.payment.refund-reconciliation")
public record PaymentRefundReconciliationProperties(
        @NotNull
        Duration checkInterval,

        @NotNull
        Duration retryDelay,

        @Min(
                value = 1,
                message = "Payment refund reconciliation batch size must be at least one"
        )
        int batchSize
) {

    public PaymentRefundReconciliationProperties {
        validatePositiveDuration(
                checkInterval,
                "Payment refund reconciliation check interval must be greater than zero"
        );
        validatePositiveDuration(
                retryDelay,
                "Payment refund reconciliation retry delay must be greater than zero"
        );
    }

    private static void validatePositiveDuration(Duration duration, String errorMessage) {
        if (duration != null && (duration.isZero() || duration.isNegative())) {
            throw new IllegalArgumentException(errorMessage);
        }
    }
}
