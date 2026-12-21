package com.driftify.payment.service.impl;

import com.driftify.exception.InvalidOperationException;
import com.driftify.payment.model.enumeration.PaymentProvider;
import com.driftify.payment.service.PaymentExpirationCandidate;
import com.driftify.payment.gateway.PaymentGateway;
import com.driftify.payment.gateway.ProviderPaymentSnapshot;
import com.driftify.payment.gateway.ProviderPaymentStatus;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class PaymentExpirationServiceImplTest {

    private static final Long PAYMENT_ID = 50L;

    private static final Long RENTAL_ID = 100L;

    private static final Long CAR_ID = 150L;

    private static final String PROVIDER_PAYMENT_ID = "pi_driftify_123";

    @Mock
    private PaymentGateway paymentGateway;

    @Mock
    private PaymentExpirationPersistenceService paymentExpirationPersistenceService;

    private PaymentExpirationServiceImpl paymentExpirationService;

    @BeforeEach
    void setUp() {
        paymentExpirationService = new PaymentExpirationServiceImpl(
                paymentGateway,
                paymentExpirationPersistenceService
        );
    }

    @Test
    void shouldExpireLocallyWhenProviderReferenceDoesNotExist() {
        PaymentExpirationCandidate candidate = createCandidate(null, null);

        when(paymentExpirationPersistenceService.expireIfStillEligible(candidate))
                .thenReturn(true);

        boolean expired = paymentExpirationService.expirePayment(candidate);

        assertTrue(expired);

        verifyNoInteractions(paymentGateway);
        verify(paymentExpirationPersistenceService).expireIfStillEligible(candidate);
    }

    @Test
    void shouldRejectProviderWithoutProviderPaymentId() {
        PaymentExpirationCandidate candidate = createCandidate(PaymentProvider.STRIPE, null);

        InvalidOperationException exception = assertThrows(
                InvalidOperationException.class,
                () -> paymentExpirationService.expirePayment(candidate)
        );

        assertEquals(
                "Payment expiration candidate has an invalid provider reference",
                exception.getMessage()
        );

        verifyNoInteractions(paymentGateway, paymentExpirationPersistenceService);
    }

    @Test
    void shouldRejectProviderPaymentIdWithoutProvider() {
        PaymentExpirationCandidate candidate = createCandidate(null, PROVIDER_PAYMENT_ID);

        assertThrows(
                InvalidOperationException.class,
                () -> paymentExpirationService.expirePayment(candidate)
        );

        verifyNoInteractions(paymentGateway, paymentExpirationPersistenceService);
    }

    @Test
    void shouldRejectBlankProviderPaymentId() {
        PaymentExpirationCandidate candidate = createCandidate(PaymentProvider.STRIPE, "   ");

        assertThrows(
                InvalidOperationException.class,
                () -> paymentExpirationService.expirePayment(candidate)
        );

        verifyNoInteractions(paymentGateway, paymentExpirationPersistenceService);
    }

    @ParameterizedTest
    @EnumSource(
            value = ProviderPaymentStatus.class,
            names = {
                    "AWAITING_PAYMENT_METHOD",
                    "AWAITING_CONFIRMATION",
                    "AWAITING_CUSTOMER_ACTION"
            }
    )
    void shouldCancelAwaitingProviderPaymentAndExpireLocally(ProviderPaymentStatus providerStatus) {
        PaymentExpirationCandidate candidate = createCandidate();

        when(paymentGateway.retrievePaymentSnapshot(PROVIDER_PAYMENT_ID))
                .thenReturn(createSnapshot(providerStatus));
        when(paymentGateway.cancelPaymentIntent(PROVIDER_PAYMENT_ID))
                .thenReturn(createSnapshot(ProviderPaymentStatus.CANCELLED));
        when(paymentExpirationPersistenceService.expireIfStillEligible(candidate))
                .thenReturn(true);

        boolean expired = paymentExpirationService.expirePayment(candidate);

        assertTrue(expired);

        verify(paymentGateway).cancelPaymentIntent(PROVIDER_PAYMENT_ID);
        verify(paymentExpirationPersistenceService).expireIfStillEligible(candidate);
    }

    @Test
    void shouldExpireLocallyWhenProviderPaymentIsAlreadyCancelled() {
        PaymentExpirationCandidate candidate = createCandidate();

        when(paymentGateway.retrievePaymentSnapshot(PROVIDER_PAYMENT_ID))
                .thenReturn(createSnapshot(ProviderPaymentStatus.CANCELLED));
        when(paymentExpirationPersistenceService.expireIfStillEligible(candidate))
                .thenReturn(true);

        boolean expired = paymentExpirationService.expirePayment(candidate);

        assertTrue(expired);

        verify(paymentGateway, never()).cancelPaymentIntent(anyString());
        verify(paymentExpirationPersistenceService).expireIfStillEligible(candidate);
    }

    @ParameterizedTest
    @EnumSource(value = ProviderPaymentStatus.class, names = {"PROCESSING", "AUTHORIZED", "SUCCEEDED"})
    void shouldNotExpireActiveProviderPayment(ProviderPaymentStatus providerStatus) {
        when(paymentGateway.retrievePaymentSnapshot(PROVIDER_PAYMENT_ID))
                .thenReturn(createSnapshot(providerStatus));

        boolean expired = paymentExpirationService.expirePayment(createCandidate());

        assertFalse(expired);

        verify(paymentGateway, never()).cancelPaymentIntent(anyString());
        verifyNoInteractions(paymentExpirationPersistenceService);
    }

    @Test
    void shouldNotExpireWhenProviderCancellationIsNotConfirmed() {
        when(paymentGateway.retrievePaymentSnapshot(PROVIDER_PAYMENT_ID))
                .thenReturn(createSnapshot(ProviderPaymentStatus.AWAITING_PAYMENT_METHOD));
        when(paymentGateway.cancelPaymentIntent(PROVIDER_PAYMENT_ID))
                .thenReturn(createSnapshot(ProviderPaymentStatus.PROCESSING));

        boolean expired = paymentExpirationService.expirePayment(createCandidate());

        assertFalse(expired);
        verifyNoInteractions(paymentExpirationPersistenceService);
    }

    @Test
    void shouldRejectRetrievedSnapshotFromAnotherProvider() {
        ProviderPaymentSnapshot snapshot = new ProviderPaymentSnapshot(
                null,
                PROVIDER_PAYMENT_ID,
                ProviderPaymentStatus.CANCELLED,
                10000L,
                0L,
                "eur"
        );

        when(paymentGateway.retrievePaymentSnapshot(PROVIDER_PAYMENT_ID))
                .thenReturn(snapshot);

        InvalidOperationException exception = assertThrows(
                InvalidOperationException.class,
                () -> paymentExpirationService.expirePayment(createCandidate())
        );

        assertEquals(
                "Payment provider does not match the expiration candidate",
                exception.getMessage()
        );

        verifyNoInteractions(paymentExpirationPersistenceService);
    }

    @Test
    void shouldRejectRetrievedSnapshotForAnotherProviderPayment() {
        ProviderPaymentSnapshot snapshot = new ProviderPaymentSnapshot(
                PaymentProvider.STRIPE,
                "pi_driftify_different",
                ProviderPaymentStatus.CANCELLED,
                10000L,
                0L,
                "eur"
        );

        when(paymentGateway.retrievePaymentSnapshot(PROVIDER_PAYMENT_ID))
                .thenReturn(snapshot);

        InvalidOperationException exception = assertThrows(
                InvalidOperationException.class,
                () -> paymentExpirationService.expirePayment(createCandidate())
        );

        assertEquals(
                "Provider payment does not match the expiration candidate",
                exception.getMessage()
        );

        verifyNoInteractions(paymentExpirationPersistenceService);
    }

    @Test
    void shouldReturnFalseWhenCandidateBecomesIneligibleDuringPersistence() {
        PaymentExpirationCandidate candidate = createCandidate();

        when(paymentGateway.retrievePaymentSnapshot(PROVIDER_PAYMENT_ID))
                .thenReturn(createSnapshot(ProviderPaymentStatus.CANCELLED));
        when(paymentExpirationPersistenceService.expireIfStillEligible(candidate))
                .thenReturn(false);

        boolean expired = paymentExpirationService.expirePayment(candidate);

        assertFalse(expired);
    }

    @Test
    void shouldRejectCancellationSnapshotForAnotherProviderPayment() {
        when(paymentGateway.retrievePaymentSnapshot(PROVIDER_PAYMENT_ID))
                .thenReturn(createSnapshot(ProviderPaymentStatus.AWAITING_PAYMENT_METHOD));
        when(paymentGateway.cancelPaymentIntent(PROVIDER_PAYMENT_ID))
                .thenReturn(new ProviderPaymentSnapshot(
                        PaymentProvider.STRIPE,
                        "pi_driftify_different",
                        ProviderPaymentStatus.CANCELLED,
                        10000L,
                        0L,
                        "eur"
                ));

        assertThrows(
                InvalidOperationException.class,
                () -> paymentExpirationService.expirePayment(createCandidate())
        );

        verifyNoInteractions(paymentExpirationPersistenceService);
    }

    private PaymentExpirationCandidate createCandidate() {
        return createCandidate(PaymentProvider.STRIPE, PROVIDER_PAYMENT_ID);
    }

    private PaymentExpirationCandidate createCandidate(
            PaymentProvider provider,
            String providerPaymentId
    ) {
        return new PaymentExpirationCandidate(
                PAYMENT_ID,
                RENTAL_ID,
                CAR_ID,
                provider,
                providerPaymentId
        );
    }

    private ProviderPaymentSnapshot createSnapshot(ProviderPaymentStatus status) {
        return new ProviderPaymentSnapshot(
                PaymentProvider.STRIPE,
                PROVIDER_PAYMENT_ID,
                status,
                10000L,
                0L,
                "eur"
        );
    }
}
