package com.driftify.payment.service.impl;

import com.driftify.payment.dto.PaymentIntentResponseDTO;
import com.driftify.payment.service.PaymentInitiationService;
import com.driftify.payment.gateway.CreatedPaymentIntent;
import com.driftify.payment.gateway.PaymentGateway;
import com.driftify.payment.service.PaymentIntentPreparation;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class PaymentInitiationServiceImpl implements PaymentInitiationService {

    private final PaymentMetadataPersistenceService paymentMetadataPersistenceService;
    private final PaymentGateway paymentGateway;

    @Override
    public PaymentIntentResponseDTO initiatePayment(Long rentalId, Long userId) {
        PaymentIntentPreparation preparation = paymentMetadataPersistenceService.preparePaymentIntent(rentalId, userId);

        CreatedPaymentIntent paymentIntent = getOrCreatePaymentIntent(preparation);

        paymentMetadataPersistenceService.saveProviderReference(preparation.request().paymentId(), userId, paymentIntent);

        return mapToResponse(preparation, paymentIntent);
    }

    private CreatedPaymentIntent getOrCreatePaymentIntent(PaymentIntentPreparation preparation) {
        if (preparation.hasProviderReference()) {
            return paymentGateway.retrievePaymentIntent(preparation.providerPaymentId());
        }

        return paymentGateway.createPaymentIntent(preparation.request());
    }

    private PaymentIntentResponseDTO mapToResponse(PaymentIntentPreparation preparation, CreatedPaymentIntent paymentIntent) {
        return PaymentIntentResponseDTO.builder()
                .paymentId(preparation.request().paymentId())
                .rentalId(preparation.request().rentalId())
                .amount(preparation.request().amount())
                .currency(preparation.request().currency())
                .paymentDueAt(preparation.paymentDueAt())
                .clientSecret(paymentIntent.clientSecret())
                .build();
    }
}