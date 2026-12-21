package com.driftify.payment.service.impl;

import com.driftify.exception.InvalidOperationException;
import com.driftify.payment.exception.PaymentProviderException;
import com.driftify.exception.UnauthorizedOperationException;
import com.driftify.payment.dto.PaymentIntentResponseDTO;
import com.driftify.payment.model.enumeration.PaymentCurrency;
import com.driftify.payment.model.enumeration.PaymentProvider;
import com.driftify.payment.gateway.CreatedPaymentIntent;
import com.driftify.payment.gateway.PaymentGateway;
import com.driftify.payment.service.PaymentIntentPreparation;
import com.driftify.payment.gateway.PaymentIntentRequest;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InOrder;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.LocalDateTime;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class PaymentInitiationServiceImplTest {

    private static final Long PAYMENT_ID = 50L;
    private static final Long RENTAL_ID = 100L;
    private static final Long RENTER_ID = 200L;
    private static final BigDecimal AMOUNT = new BigDecimal("120.00");
    private static final LocalDateTime PAYMENT_DUE_AT = LocalDateTime.of(2026, 11, 4, 12, 0);
    private static final String PROVIDER_PAYMENT_ID = "pi_driftify_123";
    private static final String CLIENT_SECRET = "pi_driftify_123_secret_test";

    @Mock
    private PaymentMetadataPersistenceService paymentMetadataPersistenceService;

    @Mock
    private PaymentGateway paymentGateway;

    private PaymentInitiationServiceImpl paymentInitiationService;

    @BeforeEach
    void setUp() {
        paymentInitiationService = new PaymentInitiationServiceImpl(
                paymentMetadataPersistenceService,
                paymentGateway
        );
    }

    @Test
    void shouldCreateNewPaymentIntent() {
        PaymentIntentPreparation preparation = createPreparation(null, null);
        CreatedPaymentIntent createdPaymentIntent = createCreatedPaymentIntent();

        when(paymentMetadataPersistenceService.preparePaymentIntent(RENTAL_ID, RENTER_ID))
                .thenReturn(preparation);
        when(paymentGateway.createPaymentIntent(preparation.request()))
                .thenReturn(createdPaymentIntent);

        PaymentIntentResponseDTO response = paymentInitiationService.initiatePayment(RENTAL_ID, RENTER_ID);

        assertAll(
                () -> assertEquals(PAYMENT_ID, response.getPaymentId()),
                () -> assertEquals(RENTAL_ID, response.getRentalId()),
                () -> assertEquals(AMOUNT, response.getAmount()),
                () -> assertEquals(PaymentCurrency.EUR, response.getCurrency()),
                () -> assertEquals(PAYMENT_DUE_AT, response.getPaymentDueAt()),
                () -> assertEquals(CLIENT_SECRET, response.getClientSecret())
        );

        InOrder callOrder = inOrder(paymentMetadataPersistenceService, paymentGateway);

        callOrder.verify(paymentMetadataPersistenceService).preparePaymentIntent(RENTAL_ID, RENTER_ID);
        callOrder.verify(paymentGateway).createPaymentIntent(preparation.request());
        callOrder.verify(paymentMetadataPersistenceService).saveProviderReference(PAYMENT_ID, RENTER_ID, createdPaymentIntent);

        verify(paymentGateway, never()).retrievePaymentIntent(anyString());
    }

    @Test
    void shouldRetrieveExistingPaymentIntent() {
        PaymentIntentPreparation preparation = createPreparation(PaymentProvider.STRIPE, PROVIDER_PAYMENT_ID);
        CreatedPaymentIntent retrievedPaymentIntent = createCreatedPaymentIntent();

        when(paymentMetadataPersistenceService.preparePaymentIntent(RENTAL_ID, RENTER_ID))
                .thenReturn(preparation);
        when(paymentGateway.retrievePaymentIntent(PROVIDER_PAYMENT_ID))
                .thenReturn(retrievedPaymentIntent);

        PaymentIntentResponseDTO response = paymentInitiationService.initiatePayment(RENTAL_ID, RENTER_ID);

        assertEquals(CLIENT_SECRET, response.getClientSecret());

        InOrder callOrder = inOrder(paymentMetadataPersistenceService, paymentGateway);

        callOrder.verify(paymentMetadataPersistenceService).preparePaymentIntent(RENTAL_ID, RENTER_ID);
        callOrder.verify(paymentGateway).retrievePaymentIntent(PROVIDER_PAYMENT_ID);
        callOrder.verify(paymentMetadataPersistenceService).saveProviderReference(PAYMENT_ID, RENTER_ID, retrievedPaymentIntent);

        verify(paymentGateway, never()).createPaymentIntent(any(PaymentIntentRequest.class));
    }

    @Test
    void shouldStopWhenPaymentPreparationFails() {
        UnauthorizedOperationException preparationException = new UnauthorizedOperationException("Only the renter can initiate payment");

        when(paymentMetadataPersistenceService.preparePaymentIntent(RENTAL_ID, RENTER_ID))
                .thenThrow(preparationException);

        UnauthorizedOperationException thrownException = assertThrows(
                UnauthorizedOperationException.class,
                () -> paymentInitiationService.initiatePayment(RENTAL_ID, RENTER_ID)
        );

        assertSame(preparationException, thrownException);

        verifyNoInteractions(paymentGateway);
        verify(paymentMetadataPersistenceService, never()).saveProviderReference(anyLong(), anyLong(), any(CreatedPaymentIntent.class));
    }

    @Test
    void shouldNotSaveProviderReferenceWhenProviderCallFails() {
        PaymentIntentPreparation preparation = createPreparation(null, null);
        PaymentProviderException providerException = new PaymentProviderException("Failed to create payment with the payment provider");

        when(paymentMetadataPersistenceService.preparePaymentIntent(RENTAL_ID, RENTER_ID))
                .thenReturn(preparation);
        when(paymentGateway.createPaymentIntent(preparation.request()))
                .thenThrow(providerException);

        PaymentProviderException thrownException = assertThrows(
                PaymentProviderException.class,
                () -> paymentInitiationService.initiatePayment(RENTAL_ID, RENTER_ID)
        );

        assertSame(providerException, thrownException);

        verify(paymentMetadataPersistenceService, never()).saveProviderReference(anyLong(), anyLong(), any(CreatedPaymentIntent.class));
    }

    @Test
    void shouldPropagateProviderReferencePersistenceFailure() {
        PaymentIntentPreparation preparation = createPreparation(null, null);
        CreatedPaymentIntent createdPaymentIntent = createCreatedPaymentIntent();
        InvalidOperationException persistenceException = new InvalidOperationException("Payment deadline has expired");

        when(paymentMetadataPersistenceService.preparePaymentIntent(RENTAL_ID, RENTER_ID))
                .thenReturn(preparation);
        when(paymentGateway.createPaymentIntent(preparation.request()))
                .thenReturn(createdPaymentIntent);
        doThrow(persistenceException)
                .when(paymentMetadataPersistenceService)
                .saveProviderReference(PAYMENT_ID, RENTER_ID, createdPaymentIntent);

        InvalidOperationException thrownException = assertThrows(
                InvalidOperationException.class,
                () -> paymentInitiationService.initiatePayment(RENTAL_ID, RENTER_ID)
        );

        assertSame(persistenceException, thrownException);
    }

    private PaymentIntentPreparation createPreparation(PaymentProvider provider, String providerPaymentId) {
        PaymentIntentRequest request = new PaymentIntentRequest(
                PAYMENT_ID,
                RENTAL_ID,
                AMOUNT,
                PaymentCurrency.EUR
        );

        return new PaymentIntentPreparation(
                request,
                provider,
                providerPaymentId,
                PAYMENT_DUE_AT
        );
    }

    private CreatedPaymentIntent createCreatedPaymentIntent() {
        return new CreatedPaymentIntent(PaymentProvider.STRIPE, PROVIDER_PAYMENT_ID, CLIENT_SECRET);
    }
}
