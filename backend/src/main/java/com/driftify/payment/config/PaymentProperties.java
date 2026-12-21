package com.driftify.payment.config;

import com.driftify.payment.model.enumeration.PaymentCurrency;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotNull;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

import java.math.BigDecimal;
import java.time.Duration;

@Validated
@ConfigurationProperties(prefix = "application.payment")
public record PaymentProperties(
        @NotNull
        @DecimalMin(
                value = "0.0",
                inclusive = false,
                message = "Platform fee rate must be greater than zero"
        )
        @DecimalMax(
                value = "1.0",
                inclusive = false,
                message = "Platform fee rate must be less than one"
        )
        BigDecimal platformFeeRate,

        @NotNull
        Duration paymentWindow,

        @NotNull
        PaymentCurrency currency
) {

    public PaymentProperties {
        if (paymentWindow != null && (paymentWindow.isZero() || paymentWindow.isNegative())) {
            throw new IllegalArgumentException("Payment window must be greater than zero");
        }
    }
}
