package com.driftify.auth.refreshtoken.config;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class RefreshTokenCookiePropertiesTest {

    @Test
    void shouldAcceptSecureCookieWithSameSiteNone() {
        assertDoesNotThrow(() -> new RefreshTokenCookieProperties(
                "driftify_refresh_token",
                "/api/v1/auth",
                true,
                "None"
        ));
    }

    @Test
    void shouldAcceptCaseInsensitiveSameSiteValue() {
        assertDoesNotThrow(() -> new RefreshTokenCookieProperties(
                "driftify_refresh_token",
                "/api/v1/auth",
                false,
                "STRICT"
        ));
    }

    @Test
    void shouldRejectCookiePathWithoutLeadingSlash() {
        IllegalArgumentException exception = assertThrows(
                IllegalArgumentException.class,
                () -> new RefreshTokenCookieProperties(
                        "driftify_refresh_token",
                        "api/v1/auth",
                        false,
                        "Strict"
                )
        );

        assertEquals(
                "Refresh-token cookie path must start with '/'",
                exception.getMessage()
        );
    }

    @Test
    void shouldRejectUnsupportedSameSiteValue() {
        IllegalArgumentException exception = assertThrows(
                IllegalArgumentException.class,
                () -> new RefreshTokenCookieProperties(
                        "driftify_refresh_token",
                        "/api/v1/auth",
                        true,
                        "Always"
                )
        );

        assertEquals(
                "Refresh-token cookie SameSite must be Strict, Lax, or None",
                exception.getMessage()
        );
    }

    @Test
    void shouldRejectInsecureCookieWithSameSiteNone() {
        IllegalArgumentException exception = assertThrows(
                IllegalArgumentException.class,
                () -> new RefreshTokenCookieProperties(
                        "driftify_refresh_token",
                        "/api/v1/auth",
                        false,
                        "None"
                )
        );

        assertEquals(
                "Refresh-token cookie must be secure when SameSite=None",
                exception.getMessage()
        );
    }
}
