package com.driftify.payment.service.impl;

import com.driftify.exception.InvalidOperationException;
import com.driftify.exception.ResourceNotFoundException;
import com.driftify.payment.model.Payment;
import com.driftify.payment.model.ProcessedPaymentWebhookEvent;
import com.driftify.payment.model.enumeration.PaymentCurrency;
import com.driftify.payment.model.enumeration.PaymentProvider;
import com.driftify.payment.model.enumeration.PaymentState;
import com.driftify.payment.repository.PaymentRepository;
import com.driftify.payment.repository.ProcessedPaymentWebhookEventRepository;
import com.driftify.payment.gateway.PaymentWebhookEvent;
import com.driftify.payment.gateway.PaymentWebhookEventType;
import com.driftify.payment.gateway.ProviderPaymentSnapshot;
import com.driftify.payment.gateway.ProviderPaymentStatus;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class PaymentWebhookPersistenceServiceTest {

    private static final Long PAYMENT_ID = 42L;
    private static final String PROVIDER_PAYMENT_ID = "pi_driftify_test";
    private static final String PROVIDER_EVENT_ID = "evt_driftify_test";
    private static final Instant CURRENT_INSTANT = Instant.parse("2026-11-07T12:00:00Z");
    private static final LocalDateTime CURRENT_TIME = LocalDateTime.ofInstant(CURRENT_INSTANT, ZoneOffset.UTC);
    private static final LocalDateTime ORIGINAL_STATUS_UPDATED_AT = CURRENT_TIME.minusMinutes(10);

    @Mock
    private PaymentRepository paymentRepository;

    @Mock
    private ProcessedPaymentWebhookEventRepository processedEventRepository;

    private PaymentWebhookPersistenceService paymentWebhookPersistenceService;

    @BeforeEach
    void setUp() {
        Clock clock = Clock.fixed(
                CURRENT_INSTANT,
                ZoneOffset.UTC
        );

        paymentWebhookPersistenceService = new PaymentWebhookPersistenceService(
                paymentRepository,
                processedEventRepository,
                clock
        );
    }

    @Test
    void shouldMarkPaymentAsSucceededAndSaveProcessedEvent() {
        Payment payment = createPayment(PaymentState.REQUIRES_PAYMENT);

        preparePayment(payment);

        paymentWebhookPersistenceService.processPaymentUpdate(
                createEvent(),
                createSnapshot(ProviderPaymentStatus.SUCCEEDED)
        );

        ArgumentCaptor<ProcessedPaymentWebhookEvent> eventCaptor =
                ArgumentCaptor.forClass(ProcessedPaymentWebhookEvent.class);

        verify(processedEventRepository).save(eventCaptor.capture());

        ProcessedPaymentWebhookEvent processedEvent = eventCaptor.getValue();

        assertAll(
                () -> assertEquals(PaymentState.SUCCEEDED, payment.getStatus()),
                () -> assertEquals(CURRENT_TIME, payment.getStatusUpdatedAt()),
                () -> assertEquals(CURRENT_TIME, payment.getPaidAt()),
                () -> assertNull(payment.getCancelledAt()),
                () -> assertEquals(PaymentProvider.STRIPE, processedEvent.getProvider()),
                () -> assertEquals(PROVIDER_EVENT_ID, processedEvent.getProviderEventId()),
                () -> assertSame(payment, processedEvent.getPayment()),
                () -> assertEquals(CURRENT_INSTANT, processedEvent.getProcessedAt())
        );

        verify(paymentRepository, never()).save(any(Payment.class));
    }

    @ParameterizedTest
    @EnumSource(value = ProviderPaymentStatus.class, names = {"PROCESSING", "AUTHORIZED"})
    void shouldMarkPaymentAsProcessing(ProviderPaymentStatus providerStatus) {
        Payment payment = createPayment(PaymentState.REQUIRES_PAYMENT);

        preparePayment(payment);

        paymentWebhookPersistenceService.processPaymentUpdate(
                createEvent(),
                createSnapshot(providerStatus)
        );

        assertAll(
                () -> assertEquals(PaymentState.PROCESSING, payment.getStatus()),
                () -> assertEquals(CURRENT_TIME, payment.getStatusUpdatedAt()),
                () -> assertNull(payment.getPaidAt())
        );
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
    void shouldMarkPaymentAsRequiringPayment(ProviderPaymentStatus providerStatus) {
        Payment payment = createPayment(PaymentState.PROCESSING);

        preparePayment(payment);

        paymentWebhookPersistenceService.processPaymentUpdate(
                createEvent(),
                createSnapshot(providerStatus)
        );

        assertAll(
                () -> assertEquals(PaymentState.REQUIRES_PAYMENT, payment.getStatus()),
                () -> assertEquals(CURRENT_TIME, payment.getStatusUpdatedAt())
        );
    }

    @Test
    void shouldMarkPaymentAsCancelled() {
        Payment payment = createPayment(PaymentState.REQUIRES_PAYMENT);

        preparePayment(payment);

        paymentWebhookPersistenceService.processPaymentUpdate(
                createEvent(),
                createSnapshot(ProviderPaymentStatus.CANCELLED)
        );

        assertAll(
                () -> assertEquals(PaymentState.CANCELLED, payment.getStatus()),
                () -> assertEquals(CURRENT_TIME, payment.getStatusUpdatedAt()),
                () -> assertEquals(CURRENT_TIME, payment.getCancelledAt())
        );
    }

    @Test
    void shouldIgnoreAlreadyProcessedEventBeforeLockingPayment() {
        when(processedEventRepository.existsByProviderAndProviderEventId(PaymentProvider.STRIPE, PROVIDER_EVENT_ID))
                .thenReturn(true);

        paymentWebhookPersistenceService.processPaymentUpdate(
                createEvent(),
                createSnapshot(ProviderPaymentStatus.SUCCEEDED)
        );

        verifyNoInteractions(paymentRepository);
        verify(processedEventRepository, never()).save(any(ProcessedPaymentWebhookEvent.class));
    }

    @Test
    void shouldIgnoreEventProcessedByConcurrentTransaction() {
        Payment payment = createPayment(PaymentState.REQUIRES_PAYMENT);

        when(processedEventRepository.existsByProviderAndProviderEventId(PaymentProvider.STRIPE, PROVIDER_EVENT_ID))
                .thenReturn(false, true);

        when(paymentRepository.findByProviderReferenceForWebhookUpdate(PaymentProvider.STRIPE, PROVIDER_PAYMENT_ID))
                .thenReturn(Optional.of(payment));

        paymentWebhookPersistenceService.processPaymentUpdate(
                createEvent(),
                createSnapshot(ProviderPaymentStatus.SUCCEEDED)
        );

        assertPaymentWasNotModified(payment);

        verify(processedEventRepository, times(2)).existsByProviderAndProviderEventId(PaymentProvider.STRIPE, PROVIDER_EVENT_ID);

        verify(processedEventRepository, never()).save(any(ProcessedPaymentWebhookEvent.class));
    }

    @Test
    void shouldRejectUnknownProviderPayment() {
        when(processedEventRepository.existsByProviderAndProviderEventId(PaymentProvider.STRIPE, PROVIDER_EVENT_ID))
                .thenReturn(false);

        when(paymentRepository.findByProviderReferenceForWebhookUpdate(PaymentProvider.STRIPE, PROVIDER_PAYMENT_ID))
                .thenReturn(Optional.empty());

        ResourceNotFoundException exception = assertThrows(
                ResourceNotFoundException.class,
                () -> paymentWebhookPersistenceService.processPaymentUpdate(
                        createEvent(),
                        createSnapshot(ProviderPaymentStatus.SUCCEEDED)
                )
        );

        assertEquals("Payment not found for provider reference", exception.getMessage());

        verify(processedEventRepository, never()).save(any(ProcessedPaymentWebhookEvent.class));
    }

    @Test
    void shouldRejectMismatchedProvider() {
        Payment payment = createPayment(PaymentState.REQUIRES_PAYMENT);

        preparePayment(payment);

        ProviderPaymentSnapshot snapshot = new ProviderPaymentSnapshot(
                null,
                PROVIDER_PAYMENT_ID,
                ProviderPaymentStatus.SUCCEEDED,
                12000L,
                12000L,
                "eur"
        );

        assertInvalidProviderData(payment, snapshot, "Payment provider does not match the webhook provider");
    }

    @Test
    void shouldRejectMismatchedProviderPaymentId() {
        Payment payment = createPayment(PaymentState.REQUIRES_PAYMENT);

        preparePayment(payment);

        ProviderPaymentSnapshot snapshot = new ProviderPaymentSnapshot(
                PaymentProvider.STRIPE,
                "pi_another_payment",
                ProviderPaymentStatus.SUCCEEDED,
                12000L,
                12000L,
                "eur"
        );

        assertInvalidProviderData(payment, snapshot, "Provider payment does not match the webhook payment");
    }

    @Test
    void shouldRejectMismatchedPaymentAmount() {
        Payment payment = createPayment(PaymentState.REQUIRES_PAYMENT);

        preparePayment(payment);

        ProviderPaymentSnapshot snapshot = new ProviderPaymentSnapshot(
                PaymentProvider.STRIPE,
                PROVIDER_PAYMENT_ID,
                ProviderPaymentStatus.SUCCEEDED,
                10000L,
                10000L,
                "eur"
        );

        assertInvalidProviderData(payment, snapshot, "Provider payment amount does not match the expected payment amount");
    }

    @Test
    void shouldRejectMismatchedCurrency() {
        Payment payment = createPayment(PaymentState.REQUIRES_PAYMENT);

        preparePayment(payment);

        ProviderPaymentSnapshot snapshot = new ProviderPaymentSnapshot(
                PaymentProvider.STRIPE,
                PROVIDER_PAYMENT_ID,
                ProviderPaymentStatus.SUCCEEDED,
                12000L,
                12000L,
                "usd"
        );

        assertInvalidProviderData(payment, snapshot, "Provider payment currency does not match the expected payment currency");
    }

    @Test
    void shouldAcceptCurrencyRegardlessOfCase() {
        Payment payment = createPayment(PaymentState.REQUIRES_PAYMENT);

        preparePayment(payment);

        ProviderPaymentSnapshot snapshot = new ProviderPaymentSnapshot(
                PaymentProvider.STRIPE,
                PROVIDER_PAYMENT_ID,
                ProviderPaymentStatus.PROCESSING,
                12000L,
                0L,
                "eUr"
        );

        paymentWebhookPersistenceService.processPaymentUpdate(createEvent(), snapshot);

        assertEquals(PaymentState.PROCESSING, payment.getStatus());
    }

    @Test
    void shouldRejectSucceededPaymentWithoutFullReceivedAmount() {
        Payment payment = createPayment(PaymentState.REQUIRES_PAYMENT);

        preparePayment(payment);

        ProviderPaymentSnapshot snapshot = new ProviderPaymentSnapshot(
                PaymentProvider.STRIPE,
                PROVIDER_PAYMENT_ID,
                ProviderPaymentStatus.SUCCEEDED,
                12000L,
                10000L,
                "eur"
        );

        assertInvalidProviderData(payment, snapshot, "Successful provider payment has not collected the full amount");
    }

    @Test
    void shouldPreserveTimestampWhenStateDoesNotChange() {
        Payment payment = createPayment(PaymentState.PROCESSING);

        preparePayment(payment);

        paymentWebhookPersistenceService.processPaymentUpdate(
                createEvent(),
                createSnapshot(ProviderPaymentStatus.PROCESSING)
        );

        assertAll(
                () -> assertEquals(PaymentState.PROCESSING, payment.getStatus()),
                () -> assertEquals(ORIGINAL_STATUS_UPDATED_AT, payment.getStatusUpdatedAt())
        );

        verify(processedEventRepository).save(any(ProcessedPaymentWebhookEvent.class));
    }

    @ParameterizedTest
    @EnumSource(
            value = ProviderPaymentStatus.class,
            names = {
                    "AWAITING_PAYMENT_METHOD",
                    "AWAITING_CONFIRMATION",
                    "AWAITING_CUSTOMER_ACTION",
                    "PROCESSING",
                    "AUTHORIZED",
                    "CANCELLED"
            }
    )
    void shouldNotDowngradeSucceededPayment(ProviderPaymentStatus providerStatus) {
        Payment payment = createPayment(PaymentState.SUCCEEDED);
        LocalDateTime originalPaidAt = ORIGINAL_STATUS_UPDATED_AT.minusMinutes(5);

        payment.setPaidAt(originalPaidAt);

        preparePayment(payment);

        paymentWebhookPersistenceService.processPaymentUpdate(
                createEvent(),
                createSnapshot(providerStatus)
        );

        assertAll(
                () -> assertEquals(PaymentState.SUCCEEDED, payment.getStatus()),
                () -> assertEquals(ORIGINAL_STATUS_UPDATED_AT, payment.getStatusUpdatedAt()),
                () -> assertEquals(originalPaidAt, payment.getPaidAt())
        );
    }

    @ParameterizedTest
    @EnumSource(
            value = PaymentState.class,
            names = {"REFUND_PENDING", "PARTIALLY_REFUNDED", "REFUNDED"}
    )
    void shouldNotOverwriteRefundState(PaymentState refundState) {
        Payment payment = createPayment(refundState);

        preparePayment(payment);

        paymentWebhookPersistenceService.processPaymentUpdate(
                createEvent(),
                createSnapshot(ProviderPaymentStatus.SUCCEEDED)
        );

        assertAll(
                () -> assertEquals(refundState, payment.getStatus()),
                () -> assertEquals(ORIGINAL_STATUS_UPDATED_AT, payment.getStatusUpdatedAt())
        );

        verify(processedEventRepository).save(any(ProcessedPaymentWebhookEvent.class));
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
    void shouldNotReopenCancelledPayment(ProviderPaymentStatus providerStatus) {
        Payment payment = createPayment(PaymentState.CANCELLED);
        LocalDateTime originalCancelledAt = ORIGINAL_STATUS_UPDATED_AT.minusMinutes(5);

        payment.setCancelledAt(originalCancelledAt);

        preparePayment(payment);

        paymentWebhookPersistenceService.processPaymentUpdate(
                createEvent(),
                createSnapshot(providerStatus)
        );

        assertAll(
                () -> assertEquals(PaymentState.CANCELLED, payment.getStatus()),
                () -> assertEquals(ORIGINAL_STATUS_UPDATED_AT, payment.getStatusUpdatedAt()),
                () -> assertEquals(originalCancelledAt, payment.getCancelledAt())
        );
    }

    @Test
    void shouldMarkCancelledPaymentAsProcessingWhenMoneyIsMoving() {
        Payment payment = createPayment(PaymentState.CANCELLED);

        preparePayment(payment);

        paymentWebhookPersistenceService.processPaymentUpdate(
                createEvent(),
                createSnapshot(ProviderPaymentStatus.PROCESSING)
        );

        assertAll(
                () -> assertEquals(PaymentState.PROCESSING, payment.getStatus()),
                () -> assertEquals(CURRENT_TIME, payment.getStatusUpdatedAt())
        );
    }

    @Test
    void shouldMarkCancelledPaymentAsSucceededWhenMoneyWasCollected() {
        Payment payment = createPayment(PaymentState.CANCELLED);

        preparePayment(payment);

        paymentWebhookPersistenceService.processPaymentUpdate(
                createEvent(),
                createSnapshot(ProviderPaymentStatus.SUCCEEDED)
        );

        assertAll(
                () -> assertEquals(PaymentState.SUCCEEDED, payment.getStatus()),
                () -> assertEquals(CURRENT_TIME, payment.getStatusUpdatedAt()),
                () -> assertEquals(CURRENT_TIME, payment.getPaidAt())
        );
    }

    @Test
    void shouldRejectStoredAmountThatCannotBeRepresentedInMinorUnits() {
        Payment payment = createPayment(PaymentState.REQUIRES_PAYMENT);
        payment.setGrossAmount(new BigDecimal("120.001"));

        preparePayment(payment);

        InvalidOperationException exception = assertThrows(
                InvalidOperationException.class,
                () -> paymentWebhookPersistenceService.processPaymentUpdate(
                        createEvent(),
                        createSnapshot(ProviderPaymentStatus.SUCCEEDED)
                )
        );

        assertEquals(
                "Stored payment amount cannot be represented in minor units",
                exception.getMessage()
        );

        assertPaymentWasNotModified(payment);

        verify(processedEventRepository, never()).save(any(ProcessedPaymentWebhookEvent.class));
    }

    private void preparePayment(Payment payment) {
        when(processedEventRepository.existsByProviderAndProviderEventId(PaymentProvider.STRIPE, PROVIDER_EVENT_ID))
                .thenReturn(false);

        when(paymentRepository.findByProviderReferenceForWebhookUpdate(PaymentProvider.STRIPE, PROVIDER_PAYMENT_ID))
                .thenReturn(Optional.of(payment));
    }

    private void assertInvalidProviderData(
            Payment payment,
            ProviderPaymentSnapshot snapshot,
            String expectedMessage
    ) {
        InvalidOperationException exception = assertThrows(
                InvalidOperationException.class,
                () -> paymentWebhookPersistenceService.processPaymentUpdate(createEvent(), snapshot)
        );

        assertEquals(expectedMessage, exception.getMessage());
        assertPaymentWasNotModified(payment);

        verify(processedEventRepository, never()).save(any(ProcessedPaymentWebhookEvent.class));
    }

    private void assertPaymentWasNotModified(Payment payment) {
        assertAll(
                () -> assertEquals(PaymentState.REQUIRES_PAYMENT, payment.getStatus()),
                () -> assertEquals(ORIGINAL_STATUS_UPDATED_AT, payment.getStatusUpdatedAt()),
                () -> assertNull(payment.getPaidAt()),
                () -> assertNull(payment.getCancelledAt())
        );
    }

    private Payment createPayment(PaymentState status) {
        return Payment.builder()
                .id(PAYMENT_ID)
                .status(status)
                .currency(PaymentCurrency.EUR)
                .provider(PaymentProvider.STRIPE)
                .providerPaymentId(PROVIDER_PAYMENT_ID)
                .grossAmount(new BigDecimal("120.00"))
                .statusUpdatedAt(ORIGINAL_STATUS_UPDATED_AT)
                .build();
    }

    private PaymentWebhookEvent createEvent() {
        return new PaymentWebhookEvent(
                PROVIDER_EVENT_ID,
                PaymentProvider.STRIPE,
                PaymentWebhookEventType.SUCCEEDED,
                PROVIDER_PAYMENT_ID,
                CURRENT_INSTANT.minusSeconds(30)
        );
    }

    private ProviderPaymentSnapshot createSnapshot(ProviderPaymentStatus status) {
        long receivedAmount = status == ProviderPaymentStatus.SUCCEEDED
                ? 12000L
                : 0L;

        return new ProviderPaymentSnapshot(
                PaymentProvider.STRIPE,
                PROVIDER_PAYMENT_ID,
                status,
                12000L,
                receivedAmount,
                "eur"
        );
    }
}
