package com.driftify.payment.repository;

import com.driftify.payment.model.ProcessedPaymentWebhookEvent;
import com.driftify.payment.model.enumeration.PaymentProvider;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

@Repository
public interface ProcessedPaymentWebhookEventRepository extends JpaRepository<ProcessedPaymentWebhookEvent, Long> {

    boolean existsByProviderAndProviderEventId(PaymentProvider provider, String providerEventId);
}