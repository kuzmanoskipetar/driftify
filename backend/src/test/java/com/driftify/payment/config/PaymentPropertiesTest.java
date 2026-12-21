package com.driftify.payment.config;

import com.driftify.payment.model.enumeration.PaymentCurrency;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.math.BigDecimal;
import java.time.Duration;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class PaymentPropertiesTest {

    @ParameterizedTest
    @ValueSource(strings = {"PT0S", "-PT1H"})
    void shouldRejectNonPositivePaymentWindow(String durationValue) {
        Duration paymentWindow = Duration.parse(durationValue);

        IllegalArgumentException exception = assertThrows(
                IllegalArgumentException.class,
                () -> new PaymentProperties(
                        new BigDecimal("0.10"),
                        paymentWindow,
                        PaymentCurrency.EUR
                )
        );

        assertEquals(
                "Payment window must be greater than zero",
                exception.getMessage()
        );
    }
}
