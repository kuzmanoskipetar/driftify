package com.driftify.auth.email.config;

import org.junit.jupiter.api.Test;

import java.net.URI;
import java.time.Duration;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertThrows;

class EmailVerificationPropertiesTest {

    private static final URI VERIFICATION_URL = URI.create("http://localhost:5173/verify-email");
    private static final String SENDER = "no-reply@driftify.test";

    @Test
    void shouldAcceptPositiveTokenExpiration() {
        assertDoesNotThrow(() -> new EmailVerificationProperties(
                Duration.ofHours(24),
                VERIFICATION_URL,
                SENDER
        ));
    }

    @Test
    void shouldRejectZeroTokenExpiration() {
        assertThrows(
                IllegalArgumentException.class,
                () -> new EmailVerificationProperties(
                        Duration.ZERO,
                        VERIFICATION_URL,
                        SENDER
                )
        );
    }

    @Test
    void shouldRejectNegativeTokenExpiration() {
        assertThrows(
                IllegalArgumentException.class,
                () -> new EmailVerificationProperties(
                        Duration.ofHours(-1),
                        VERIFICATION_URL,
                        SENDER
                )
        );
    }
}
