package com.driftify.auth.tokenmaintenance.config;

import org.junit.jupiter.api.Test;

import java.time.Duration;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertThrows;

class OneTimeTokenCleanupPropertiesTest {

    @Test
    void shouldAcceptPositiveCleanupConfiguration() {
        assertDoesNotThrow(() -> new OneTimeTokenCleanupProperties(
                Duration.ofHours(1),
                Duration.ofDays(30),
                500
        ));
    }

    @Test
    void shouldRejectNonPositiveCleanupInterval() {
        assertThrows(
                IllegalArgumentException.class,
                () -> new OneTimeTokenCleanupProperties(
                        Duration.ZERO,
                        Duration.ofDays(30),
                        500
                )
        );
    }

    @Test
    void shouldRejectNegativeRetentionPeriod() {
        assertThrows(
                IllegalArgumentException.class,
                () -> new OneTimeTokenCleanupProperties(
                        Duration.ofHours(1),
                        Duration.ofDays(-1),
                        500
                )
        );
    }
}
