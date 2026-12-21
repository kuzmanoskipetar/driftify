package com.driftify.auth.security.config;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class CorsPropertiesTest {

    @Test
    void shouldAcceptExactHttpAndHttpsOrigins() {
        assertDoesNotThrow(() -> new CorsProperties(List.of(
                "http://localhost:5173",
                "https://driftify.example.com"
        )));
    }

    @Test
    void shouldRejectWildcardOrigin() {
        IllegalArgumentException exception = assertThrows(
                IllegalArgumentException.class,
                () -> new CorsProperties(List.of("*"))
        );

        assertEquals(
                "Wildcard CORS origin is not allowed when credentials are enabled",
                exception.getMessage()
        );
    }

    @Test
    void shouldRejectWildcardSubdomainOrigin() {
        IllegalArgumentException exception = assertThrows(
                IllegalArgumentException.class,
                () -> new CorsProperties(List.of("https://*.driftify.example.com"))
        );

        assertEquals(
                "Wildcard CORS origin is not allowed when credentials are enabled",
                exception.getMessage()
        );
    }

    @Test
    void shouldRejectOriginContainingPath() {
        IllegalArgumentException exception = assertThrows(
                IllegalArgumentException.class,
                () -> new CorsProperties(List.of("https://driftify.example.com/app"))
        );

        assertEquals(
                "CORS origin must contain only an HTTP or HTTPS scheme, host, and optional port: " +
                        "https://driftify.example.com/app",
                exception.getMessage()
        );
    }

    @Test
    void shouldRejectNonHttpOrigin() {
        assertThrows(
                IllegalArgumentException.class,
                () -> new CorsProperties(List.of("ftp://driftify.example.com"))
        );
    }

    @Test
    void shouldRejectRelativeOrigin() {
        assertThrows(
                IllegalArgumentException.class,
                () -> new CorsProperties(List.of("driftify.example.com"))
        );
    }
}
