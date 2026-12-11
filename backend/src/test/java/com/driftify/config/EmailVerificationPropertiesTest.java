package com.driftify.config;

import org.junit.jupiter.api.Test;

import java.time.Duration;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertThrows;

class EmailVerificationPropertiesTest {

    @Test
    void shouldAcceptPositiveTokenExpiration() {
        assertDoesNotThrow(() -> new EmailVerificationProperties(Duration.ofHours(24)));
    }

    @Test
    void shouldRejectZeroTokenExpiration() {
        assertThrows(
                IllegalArgumentException.class,
                () -> new EmailVerificationProperties(Duration.ZERO)
        );
    }

    @Test
    void shouldRejectNegativeTokenExpiration() {
        assertThrows(
                IllegalArgumentException.class,
                () -> new EmailVerificationProperties(Duration.ofHours(-1))
        );
    }
}
