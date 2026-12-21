package com.driftify.auth.login.ratelimit;

import org.junit.jupiter.api.Test;

import java.time.Duration;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertThrows;

class LoginRateLimitPropertiesTest {

    @Test
    void shouldAcceptPositiveRateLimitConfiguration() {
        assertDoesNotThrow(() -> new LoginRateLimitProperties(
                20,
                Duration.ofMinutes(1),
                10_000
        ));
    }

    @Test
    void shouldRejectZeroWindow() {
        assertThrows(
                IllegalArgumentException.class,
                () -> new LoginRateLimitProperties(20, Duration.ZERO, 10_000)
        );
    }

    @Test
    void shouldRejectNegativeWindow() {
        assertThrows(
                IllegalArgumentException.class,
                () -> new LoginRateLimitProperties(
                        20,
                        Duration.ofMinutes(-1),
                        10_000
                )
        );
    }
}
