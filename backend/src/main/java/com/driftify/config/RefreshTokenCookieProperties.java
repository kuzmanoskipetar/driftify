package com.driftify.config;

import jakarta.validation.constraints.NotBlank;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

@Validated
@ConfigurationProperties(prefix = "application.security.refresh-token.cookie")
public record RefreshTokenCookieProperties(
        @NotBlank
        String name,

        @NotBlank
        String path,

        boolean secure,

        @NotBlank
        String sameSite
) {}
