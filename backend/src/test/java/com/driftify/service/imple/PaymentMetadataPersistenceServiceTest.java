package com.driftify.service.imple;

import com.driftify.exception.InvalidOperationException;
import com.driftify.exception.ResourceNotFoundException;
import com.driftify.exception.UnauthorizedOperationException;
import com.driftify.model.Payment;
import com.driftify.model.Rental;
import com.driftify.model.User;
import com.driftify.model.enumeration.PaymentCurrency;
import com.driftify.model.enumeration.PaymentProvider;
import com.driftify.model.enumeration.PaymentState;
import com.driftify.model.enumeration.RentalStatus;
import com.driftify.repository.PaymentRepository;
import com.driftify.service.payment.CreatedPaymentIntent;
import com.driftify.service.payment.PaymentIntentPreparation;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class PaymentMetadataPersistenceServiceTest {

    private static final Long PAYMENT_ID = 50L;

    private static final Long RENTAL_ID = 100L;

    private static final Long RENTER_ID = 200L;

    private static final Long OTHER_USER_ID = 300L;

    private static final LocalDateTime CURRENT_TIME = LocalDateTime.of(2026, 11, 3, 12, 0);

    private static final LocalDateTime PAYMENT_DUE_AT = CURRENT_TIME.plusHours(12);

    private static final String PROVIDER_PAYMENT_ID = "pi_driftify_123";

    @Mock
    private PaymentRepository paymentRepository;

    private PaymentMetadataPersistenceService paymentMetadataPersistenceService;

    @BeforeEach
    void setUp() {
        Clock clock = Clock.fixed(
                CURRENT_TIME.toInstant(ZoneOffset.UTC),
                ZoneOffset.UTC
        );

        paymentMetadataPersistenceService = new PaymentMetadataPersistenceService(paymentRepository, clock);
    }

    @Test
    void shouldPrepareNewPaymentIntent() {
        Payment payment = createPayment();

        when(paymentRepository.findByRentalId(RENTAL_ID))
                .thenReturn(Optional.of(payment));

        PaymentIntentPreparation preparation = paymentMetadataPersistenceService.preparePaymentIntent(RENTAL_ID, RENTER_ID);

        assertAll(
                () -> assertEquals(PAYMENT_ID, preparation.request().paymentId()),
                () -> assertEquals(RENTAL_ID, preparation.request().rentalId()),
                () -> assertEquals(new BigDecimal("120.00"), preparation.request().amount()),
                () -> assertEquals(PaymentCurrency.EUR, preparation.request().currency()),
                () -> assertEquals(PAYMENT_DUE_AT, preparation.paymentDueAt()),
                () -> assertNull(preparation.provider()),
                () -> assertNull(preparation.providerPaymentId()),
                () -> assertFalse(preparation.hasProviderReference())
        );

        verify(paymentRepository).findByRentalId(RENTAL_ID);
    }

    @Test
    void shouldPrepareExistingProviderPaymentIntent() {
        Payment payment = createPayment();
        payment.setProvider(PaymentProvider.STRIPE);
        payment.setProviderPaymentId(PROVIDER_PAYMENT_ID);

        when(paymentRepository.findByRentalId(RENTAL_ID))
                .thenReturn(Optional.of(payment));

        PaymentIntentPreparation preparation = paymentMetadataPersistenceService.preparePaymentIntent(RENTAL_ID, RENTER_ID);

        assertAll(
                () -> assertEquals(PaymentProvider.STRIPE, preparation.provider()),
                () -> assertEquals(PROVIDER_PAYMENT_ID, preparation.providerPaymentId()),
                () -> assertTrue(preparation.hasProviderReference())
        );
    }

    @Test
    void shouldRejectPaymentPreparationWhenPaymentDoesNotExist() {
        when(paymentRepository.findByRentalId(RENTAL_ID))
                .thenReturn(Optional.empty());

        ResourceNotFoundException exception = assertThrows(
                ResourceNotFoundException.class,
                () -> paymentMetadataPersistenceService.preparePaymentIntent(RENTAL_ID, RENTER_ID)
        );

        assertEquals(
                "Payment not found for rental",
                exception.getMessage()
        );
    }

    @Test
    void shouldRejectPaymentPreparationByAnotherUser() {
        Payment payment = createPayment();

        when(paymentRepository.findByRentalId(RENTAL_ID))
                .thenReturn(Optional.of(payment));

        UnauthorizedOperationException exception = assertThrows(
                UnauthorizedOperationException.class,
                () -> paymentMetadataPersistenceService.preparePaymentIntent(RENTAL_ID, OTHER_USER_ID)
        );

        assertEquals(
                "Only the renter can initiate payment",
                exception.getMessage()
        );
    }

    @Test
    void shouldRejectPaymentPreparationWhenRentalIsNotApproved() {
        Payment payment = createPayment();
        payment.getRental().setStatus(RentalStatus.CANCELLED);

        when(paymentRepository.findByRentalId(RENTAL_ID))
                .thenReturn(Optional.of(payment));

        InvalidOperationException exception = assertThrows(
                InvalidOperationException.class,
                () -> paymentMetadataPersistenceService.preparePaymentIntent(RENTAL_ID, RENTER_ID)
        );

        assertEquals(
                "Payment can only be initiated for an approved rental",
                exception.getMessage()
        );
    }

    @Test
    void shouldRejectPaymentPreparationWhenPaymentIsNotAwaitingPayment() {
        Payment payment = createPayment();
        payment.setStatus(PaymentState.SUCCEEDED);

        when(paymentRepository.findByRentalId(RENTAL_ID))
                .thenReturn(Optional.of(payment));

        InvalidOperationException exception = assertThrows(
                InvalidOperationException.class,
                () -> paymentMetadataPersistenceService.preparePaymentIntent(RENTAL_ID, RENTER_ID)
        );

        assertEquals(
                "Payment is not awaiting payment",
                exception.getMessage()
        );
    }

    @Test
    void shouldRejectPaymentPreparationAtPaymentDeadline() {
        Payment payment = createPayment();
        payment.setPaymentDueAt(CURRENT_TIME);

        when(paymentRepository.findByRentalId(RENTAL_ID))
                .thenReturn(Optional.of(payment));

        InvalidOperationException exception = assertThrows(
                InvalidOperationException.class,
                () -> paymentMetadataPersistenceService.preparePaymentIntent(RENTAL_ID, RENTER_ID)
        );

        assertEquals(
                "Payment deadline has expired",
                exception.getMessage()
        );
    }

    @Test
    void shouldSaveProviderReference() {
        Payment payment = createPayment();

        CreatedPaymentIntent createdPaymentIntent =
                createCreatedPaymentIntent();

        when(paymentRepository.findByIdForProviderReferenceUpdate(PAYMENT_ID))
                .thenReturn(Optional.of(payment));

        paymentMetadataPersistenceService.saveProviderReference(PAYMENT_ID, RENTER_ID, createdPaymentIntent);

        assertAll(
                () -> assertEquals(PaymentProvider.STRIPE, payment.getProvider()),
                () -> assertEquals(PROVIDER_PAYMENT_ID, payment.getProviderPaymentId()),
                () -> assertEquals(CURRENT_TIME, payment.getPaymentInitiatedAt())
        );

        verify(paymentRepository).findByIdForProviderReferenceUpdate(PAYMENT_ID);

        verify(paymentRepository, never()).save(any(Payment.class));
    }

    @Test
    void shouldTreatSameExistingProviderReferenceAsIdempotent() {
        LocalDateTime originalInitiatedAt =
                CURRENT_TIME.minusMinutes(10);

        Payment payment = createPayment();
        payment.setProvider(PaymentProvider.STRIPE);
        payment.setProviderPaymentId(PROVIDER_PAYMENT_ID);
        payment.setPaymentInitiatedAt(originalInitiatedAt);

        when(paymentRepository.findByIdForProviderReferenceUpdate(PAYMENT_ID))
                .thenReturn(Optional.of(payment));

        paymentMetadataPersistenceService.saveProviderReference(PAYMENT_ID, RENTER_ID, createCreatedPaymentIntent());

        assertAll(
                () -> assertEquals(PaymentProvider.STRIPE, payment.getProvider()),
                () -> assertEquals(PROVIDER_PAYMENT_ID, payment.getProviderPaymentId()),
                () -> assertEquals(originalInitiatedAt, payment.getPaymentInitiatedAt())
        );

        verify(paymentRepository, never()).save(any(Payment.class));
    }

    @Test
    void shouldRejectConflictingProviderReference() {
        Payment payment = createPayment();
        payment.setProvider(PaymentProvider.STRIPE);
        payment.setProviderPaymentId("pi_existing_payment");

        when(paymentRepository.findByIdForProviderReferenceUpdate(PAYMENT_ID))
                .thenReturn(Optional.of(payment));

        InvalidOperationException exception = assertThrows(
                InvalidOperationException.class,
                () -> paymentMetadataPersistenceService.saveProviderReference(PAYMENT_ID, RENTER_ID, createCreatedPaymentIntent())
        );

        assertEquals(
                "Payment is already linked to another provider payment",
                exception.getMessage()
        );

        assertAll(
                () -> assertEquals(PaymentProvider.STRIPE, payment.getProvider()),
                () -> assertEquals("pi_existing_payment", payment.getProviderPaymentId()),
                () -> assertNull(payment.getPaymentInitiatedAt())
        );
    }

    private Payment createPayment() {
        User renter = User.builder()
                .id(RENTER_ID)
                .build();

        Rental rental = Rental.builder()
                .id(RENTAL_ID)
                .renter(renter)
                .status(RentalStatus.APPROVED)
                .build();

        return Payment.builder()
                .id(PAYMENT_ID)
                .rental(rental)
                .status(PaymentState.REQUIRES_PAYMENT)
                .currency(PaymentCurrency.EUR)
                .grossAmount(new BigDecimal("120.00"))
                .paymentDueAt(PAYMENT_DUE_AT)
                .build();
    }

    private CreatedPaymentIntent createCreatedPaymentIntent() {
        return new CreatedPaymentIntent(
                PaymentProvider.STRIPE,
                PROVIDER_PAYMENT_ID,
                "pi_driftify_123_secret_test"
        );
    }
}
