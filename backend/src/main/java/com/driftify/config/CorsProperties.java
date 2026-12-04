package com.driftify.config;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

import java.util.List;

@Validated
@ConfigurationProperties(prefix = "application.security.cors")
public record CorsProperties(
        @NotEmpty(message = "At least one CORS origin is required")
        List<@NotBlank(message = "CORS origins cannot be blank") String> allowedOrigins
) {
}
