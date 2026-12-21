package com.driftify.payment.config;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.time.Duration;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class PaymentExpirationPropertiesTest {

    @ParameterizedTest
    @ValueSource(strings = {"PT0S", "-PT1M"})
    void shouldRejectNonPositiveCheckInterval(String durationValue) {
        Duration checkInterval = Duration.parse(durationValue);

        IllegalArgumentException exception = assertThrows(
                IllegalArgumentException.class,
                () -> new PaymentExpirationProperties(checkInterval, 100)
        );

        assertEquals(
                "Payment expiration check interval must be greater than zero",
                exception.getMessage()
        );
    }

    @Test
    void shouldCreateValidPaymentExpirationProperties() {
        PaymentExpirationProperties properties = new PaymentExpirationProperties(
                Duration.ofMinutes(5),
                100
        );

        assertEquals(Duration.ofMinutes(5), properties.checkInterval());
        assertEquals(100, properties.batchSize());
    }
}
