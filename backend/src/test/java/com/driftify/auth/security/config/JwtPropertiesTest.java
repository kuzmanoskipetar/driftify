package com.driftify.auth.security.config;

import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.Base64;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class JwtPropertiesTest {

    private static final String VALID_SECRET_KEY = Base64.getEncoder()
            .encodeToString(
                    "01234567890123456789012345678901"
                            .getBytes(StandardCharsets.UTF_8)
            );

    @Test
    void shouldRejectNonPositiveAccessTokenExpiration() {
        IllegalArgumentException exception = assertThrows(
                IllegalArgumentException.class,
                () -> createProperties(VALID_SECRET_KEY, Duration.ZERO)
        );

        assertEquals(
                "JWT access token expiration must be greater than zero",
                exception.getMessage()
        );
    }

    @Test
    void shouldRejectInvalidBase64SecretKey() {
        IllegalArgumentException exception = assertThrows(
                IllegalArgumentException.class,
                () -> createProperties("not-valid-base64!", Duration.ofHours(1))
        );

        assertEquals("JWT secret key must be valid Base64", exception.getMessage());
    }

    @Test
    void shouldRejectSecretKeyShorterThanHs256Requirement() {
        String weakSecretKey = Base64.getEncoder()
                .encodeToString("short-secret".getBytes(StandardCharsets.UTF_8));

        IllegalArgumentException exception = assertThrows(
                IllegalArgumentException.class,
                () -> createProperties(weakSecretKey, Duration.ofHours(1))
        );

        assertEquals(
                "JWT secret key must contain at least 32 decoded bytes for HS256",
                exception.getMessage()
        );
    }

    private JwtProperties createProperties(String secretKey, Duration accessTokenExpiration) {
        return new JwtProperties(
                secretKey,
                accessTokenExpiration,
                "driftify-api",
                "driftify-client"
        );
    }
}
