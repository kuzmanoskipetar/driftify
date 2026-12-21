package com.driftify.payment.service.event;

import com.driftify.payment.service.PaymentCancellationService;
import com.driftify.payment.service.PaymentCancellationCandidate;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class PaymentCancellationRequestedEventListenerTest {

    @Mock
    private PaymentCancellationService paymentCancellationService;

    private PaymentCancellationRequestedEventListener eventListener;

    @BeforeEach
    void setUp() {
        eventListener = new PaymentCancellationRequestedEventListener(paymentCancellationService);
    }

    @Test
    void shouldCancelProviderPayment() {
        PaymentCancellationCandidate candidate = mock(PaymentCancellationCandidate.class);

        eventListener.handleCancellationRequest(new PaymentCancellationRequestedEvent(candidate));

        verify(paymentCancellationService).cancelProviderPayment(candidate);
    }

    @Test
    void shouldAllowRecoveryTaskToRetryWhenImmediateCancellationFails() {
        PaymentCancellationCandidate candidate = mock(PaymentCancellationCandidate.class);

        doThrow(new RuntimeException("Stripe unavailable"))
                .when(paymentCancellationService)
                .cancelProviderPayment(candidate);

        assertDoesNotThrow(
                () -> eventListener.handleCancellationRequest(new PaymentCancellationRequestedEvent(candidate))
        );
    }
}
