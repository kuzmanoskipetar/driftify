package com.driftify.config;

import jakarta.validation.constraints.NotNull;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

import java.time.ZoneId;

@Validated
@ConfigurationProperties(prefix = "application.time")
public record BusinessTimeProperties(
        @NotNull(message = "Application business timezone is required")
        ZoneId zone
) {
}
