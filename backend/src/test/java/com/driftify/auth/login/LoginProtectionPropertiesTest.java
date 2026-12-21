package com.driftify.auth.login;

import org.junit.jupiter.api.Test;

import java.time.Duration;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertThrows;

class LoginProtectionPropertiesTest {

    @Test
    void shouldAcceptPositiveLockDuration() {
        assertDoesNotThrow(() -> new LoginProtectionProperties(
                5,
                Duration.ofMinutes(15)
        ));
    }

    @Test
    void shouldRejectZeroLockDuration() {
        assertThrows(
                IllegalArgumentException.class,
                () -> new LoginProtectionProperties(5, Duration.ZERO)
        );
    }

    @Test
    void shouldRejectNegativeLockDuration() {
        assertThrows(
                IllegalArgumentException.class,
                () -> new LoginProtectionProperties(5, Duration.ofMinutes(-1))
        );
    }
}
