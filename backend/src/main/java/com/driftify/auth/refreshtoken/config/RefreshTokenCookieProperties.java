package com.driftify.auth.refreshtoken.config;

import jakarta.validation.constraints.NotBlank;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

import java.util.Locale;
import java.util.Set;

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
) {

    private static final Set<String> SUPPORTED_SAME_SITE_VALUES = Set.of("strict", "lax", "none");

    public RefreshTokenCookieProperties {
        validatePath(path);
        validateSameSite(sameSite, secure);
    }

    private static void validatePath(String path) {
        if (path == null || path.isBlank()) {
            return;
        }

        if (!path.startsWith("/")) {
            throw new IllegalArgumentException("Refresh-token cookie path must start with '/'");
        }
    }

    private static void validateSameSite(String sameSite, boolean secure) {
        if (sameSite == null || sameSite.isBlank()) {
            return;
        }

        String normalizedSameSite = sameSite.toLowerCase(Locale.ROOT);

        if (!SUPPORTED_SAME_SITE_VALUES.contains(normalizedSameSite)) {
            throw new IllegalArgumentException("Refresh-token cookie SameSite must be Strict, Lax, or None");
        }

        if (normalizedSameSite.equals("none") && !secure) {
            throw new IllegalArgumentException("Refresh-token cookie must be secure when SameSite=None");
        }
    }
}
