package com.driftify.auth.refreshtoken.config;

import org.junit.jupiter.api.Test;

import java.time.Duration;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class RefreshTokenPropertiesTest {

    @Test
    void shouldRejectNonPositiveRefreshTokenExpiration() {
        IllegalArgumentException exception = assertThrows(
                IllegalArgumentException.class,
                () -> new RefreshTokenProperties(Duration.ZERO)
        );

        assertEquals(
                "Refresh token expiration must be greater than zero",
                exception.getMessage()
        );
    }
}
