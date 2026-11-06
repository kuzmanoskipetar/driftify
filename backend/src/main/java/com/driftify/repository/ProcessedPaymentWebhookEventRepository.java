package com.driftify.repository;

import com.driftify.model.ProcessedPaymentWebhookEvent;
import com.driftify.model.enumeration.PaymentProvider;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

@Repository
public interface ProcessedPaymentWebhookEventRepository extends JpaRepository<ProcessedPaymentWebhookEvent, Long> {

    boolean existsByProviderAndProviderEventId(PaymentProvider provider, String providerEventId);
}