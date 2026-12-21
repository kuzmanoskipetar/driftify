package com.driftify.auth.security.config;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

import java.net.URI;
import java.util.List;

@Validated
@ConfigurationProperties(prefix = "application.security.cors")
public record CorsProperties(
        @NotEmpty(message = "At least one CORS origin is required")
        List<@NotBlank(message = "CORS origins cannot be blank") String> allowedOrigins
) {

    public CorsProperties {
        if (allowedOrigins != null) {
            allowedOrigins.forEach(CorsProperties::validateOrigin);
        }
    }

    private static void validateOrigin(String origin) {
        if (origin == null || origin.isBlank()) {
            return;
        }

        if (origin.contains("*")) {
            throw new IllegalArgumentException("Wildcard CORS origin is not allowed when credentials are enabled");
        }

        URI uri;

        try {
            uri = URI.create(origin);
        } catch (IllegalArgumentException exception) {
            throw invalidOrigin(origin, exception);
        }

        boolean validScheme = "http".equalsIgnoreCase(uri.getScheme()) || "https".equalsIgnoreCase(uri.getScheme());

        if (!validScheme
                || uri.getHost() == null
                || uri.getUserInfo() != null
                || (uri.getPath() != null && !uri.getPath().isEmpty())
                || uri.getQuery() != null
                || uri.getFragment() != null) {
            throw invalidOrigin(origin, null);
        }
    }

    private static IllegalArgumentException invalidOrigin(String origin, Throwable cause) {
        return new IllegalArgumentException("CORS origin must contain only an HTTP or HTTPS scheme, host, and optional port: " + origin, cause);
    }
}
