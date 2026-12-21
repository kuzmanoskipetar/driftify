package com.driftify.auth.refreshtoken.config;

import org.junit.jupiter.api.Test;

import java.time.Duration;

import static org.junit.jupiter.api.Assertions.assertAll;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class RefreshTokenCleanupPropertiesTest {

    @Test
    void shouldRejectNonPositiveCleanupInterval() {
        IllegalArgumentException exception = assertThrows(
                IllegalArgumentException.class,
                () -> new RefreshTokenCleanupProperties(
                        Duration.ZERO,
                        Duration.ofDays(30),
                        500
                )
        );

        assertEquals(
                "Refresh token cleanup interval must be greater than zero",
                exception.getMessage()
        );
    }

    @Test
    void shouldRejectNegativeRetentionPeriod() {
        IllegalArgumentException exception = assertThrows(
                IllegalArgumentException.class,
                () -> new RefreshTokenCleanupProperties(
                        Duration.ofHours(1),
                        Duration.ofDays(-1),
                        500
                )
        );

        assertEquals(
                "Refresh token retention period must not be negative",
                exception.getMessage()
        );
    }

    @Test
    void shouldCreateValidCleanupProperties() {
        RefreshTokenCleanupProperties properties = new RefreshTokenCleanupProperties(
                Duration.ofHours(1),
                Duration.ofDays(30),
                500
        );

        assertAll(
                () -> assertEquals(Duration.ofHours(1), properties.checkInterval()),
                () -> assertEquals(Duration.ofDays(30), properties.retentionPeriod()),
                () -> assertEquals(500, properties.batchSize())
        );
    }
}
