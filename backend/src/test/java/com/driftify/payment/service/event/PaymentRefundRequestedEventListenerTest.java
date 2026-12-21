package com.driftify.payment.service.event;

import com.driftify.payment.service.PaymentRefundService;
import com.driftify.payment.gateway.PaymentRefundRequest;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class PaymentRefundRequestedEventListenerTest {

    @Mock
    private PaymentRefundService paymentRefundService;

    private PaymentRefundRequestedEventListener eventListener;

    @BeforeEach
    void setUp() {
        eventListener = new PaymentRefundRequestedEventListener(paymentRefundService);
    }

    @Test
    void shouldExecutePreparedRefund() {
        PaymentRefundRequest request = mock(PaymentRefundRequest.class);

        eventListener.handleRefundRequest(new PaymentRefundRequestedEvent(request));

        verify(paymentRefundService).executePreparedRefund(request);
    }

    @Test
    void shouldAllowRecoveryTaskToRetryWhenImmediateExecutionFails() {
        PaymentRefundRequest request = mock(PaymentRefundRequest.class);

        doThrow(new RuntimeException("Stripe unavailable"))
                .when(paymentRefundService)
                .executePreparedRefund(request);

        assertDoesNotThrow(
                () -> eventListener.handleRefundRequest(new PaymentRefundRequestedEvent(request))
        );

        verify(paymentRefundService).executePreparedRefund(request);
    }
}
