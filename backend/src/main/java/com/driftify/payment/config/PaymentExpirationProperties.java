package com.driftify.payment.config;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

import java.time.Duration;

@Validated
@ConfigurationProperties(prefix = "application.payment.expiration")
public record PaymentExpirationProperties(
        @NotNull
        Duration checkInterval,

        @Min(
                value = 1,
                message = "Payment expiration batch size must be at least one"
        )
        int batchSize
) {

    public PaymentExpirationProperties {
        if (checkInterval != null && (checkInterval.isZero() || checkInterval.isNegative())) {
            throw new IllegalArgumentException("Payment expiration check interval must be greater than zero");
        }
    }
}