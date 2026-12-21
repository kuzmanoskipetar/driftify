package com.driftify.payment.config;

import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Configuration;

@Configuration
@EnableConfigurationProperties({
        PaymentProperties.class,
        PaymentExpirationProperties.class,
        PaymentRefundRecoveryProperties.class,
        PaymentRefundReconciliationProperties.class,
        PaymentCancellationRecoveryProperties.class
})
public class PaymentConfig {
}
