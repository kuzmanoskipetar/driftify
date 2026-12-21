package com.driftify.rental.config;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

import java.time.Duration;

@Validated
@ConfigurationProperties(prefix = "application.rental.no-show")
public record RentalNoShowProperties(
        @NotNull
        Duration checkInterval,

        @Min(
                value = 1,
                message = "Rental no-show batch size must be at least one"
        )
        int batchSize
) {

    public RentalNoShowProperties {
        if (checkInterval != null && (checkInterval.isZero() || checkInterval.isNegative())) {
            throw new IllegalArgumentException("Rental no-show check interval must be greater than zero");
        }
    }
}
