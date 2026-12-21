package com.driftify.payment.config;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.time.Duration;

import static org.junit.jupiter.api.Assertions.assertAll;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class PaymentRefundReconciliationPropertiesTest {

    @ParameterizedTest
    @ValueSource(strings = {"PT0S", "-PT1M"})
    void shouldRejectNonPositiveCheckInterval(String durationValue) {
        Duration checkInterval = Duration.parse(durationValue);

        IllegalArgumentException exception = assertThrows(
                IllegalArgumentException.class,
                () -> new PaymentRefundReconciliationProperties(
                        checkInterval,
                        Duration.ofMinutes(5),
                        100
                )
        );

        assertEquals(
                "Payment refund reconciliation check interval must be greater than zero",
                exception.getMessage()
        );
    }

    @ParameterizedTest
    @ValueSource(strings = {"PT0S", "-PT1M"})
    void shouldRejectNonPositiveRetryDelay(String durationValue) {
        Duration retryDelay = Duration.parse(durationValue);

        IllegalArgumentException exception = assertThrows(
                IllegalArgumentException.class,
                () -> new PaymentRefundReconciliationProperties(
                        Duration.ofMinutes(5),
                        retryDelay,
                        100
                )
        );

        assertEquals(
                "Payment refund reconciliation retry delay must be greater than zero",
                exception.getMessage()
        );
    }

    @Test
    void shouldCreateValidPaymentRefundReconciliationProperties() {
        PaymentRefundReconciliationProperties properties = new PaymentRefundReconciliationProperties(
                Duration.ofMinutes(5),
                Duration.ofMinutes(5),
                100
        );

        assertAll(
                () -> assertEquals(Duration.ofMinutes(5), properties.checkInterval()),
                () -> assertEquals(Duration.ofMinutes(5), properties.retryDelay()),
                () -> assertEquals(100, properties.batchSize())
        );
    }
}
