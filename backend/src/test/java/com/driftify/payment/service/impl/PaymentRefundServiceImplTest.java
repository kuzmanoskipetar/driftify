package com.driftify.payment.service.impl;

import com.driftify.exception.InvalidOperationException;
import com.driftify.payment.exception.PaymentProviderException;
import com.driftify.payment.model.enumeration.PaymentCurrency;
import com.driftify.payment.model.enumeration.PaymentProvider;
import com.driftify.payment.gateway.PaymentGateway;
import com.driftify.payment.gateway.PaymentRefundRequest;
import com.driftify.payment.service.PaymentRefundReconciliationCandidate;
import com.driftify.payment.gateway.ProviderRefundSnapshot;
import com.driftify.payment.gateway.ProviderRefundStatus;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InOrder;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;

import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class PaymentRefundServiceImplTest {

    private static final Long PAYMENT_ID = 50L;

    private static final Long REFUND_ID = 75L;

    private static final String PROVIDER_PAYMENT_ID = "pi_driftify_123";

    private static final String PROVIDER_REFUND_ID = "re_driftify_123";

    @Mock
    private PaymentRefundMetadataPersistenceService paymentRefundMetadataPersistenceService;

    @Mock
    private PaymentGateway paymentGateway;

    private PaymentRefundServiceImpl paymentRefundService;

    @BeforeEach
    void setUp() {
        paymentRefundService = new PaymentRefundServiceImpl(
                paymentRefundMetadataPersistenceService,
                paymentGateway
        );
    }

    @Test
    void shouldCreateAndPersistProviderRefund() {
        PaymentRefundRequest request = createRefundRequest();
        ProviderRefundSnapshot snapshot = createProviderSnapshot();

        when(paymentRefundMetadataPersistenceService.prepareRefund(PAYMENT_ID))
                .thenReturn(request);
        when(paymentGateway.createRefund(request))
                .thenReturn(snapshot);

        paymentRefundService.refundPayment(PAYMENT_ID);

        InOrder callOrder = inOrder(paymentRefundMetadataPersistenceService, paymentGateway);

        callOrder.verify(paymentRefundMetadataPersistenceService).prepareRefund(PAYMENT_ID);
        callOrder.verify(paymentGateway).createRefund(request);
        callOrder.verify(paymentRefundMetadataPersistenceService).saveProviderResult(request, snapshot);
    }

    @Test
    void shouldRetryAndPersistExistingRequestedRefund() {
        PaymentRefundRequest request = createRefundRequest();
        ProviderRefundSnapshot snapshot = createProviderSnapshot();

        when(paymentRefundMetadataPersistenceService.prepareRefundRetry(PAYMENT_ID, REFUND_ID))
                .thenReturn(request);
        when(paymentGateway.createRefund(request))
                .thenReturn(snapshot);

        paymentRefundService.retryRefund(PAYMENT_ID, REFUND_ID);

        InOrder callOrder = inOrder(paymentRefundMetadataPersistenceService, paymentGateway);

        callOrder.verify(paymentRefundMetadataPersistenceService).prepareRefundRetry(PAYMENT_ID, REFUND_ID);
        callOrder.verify(paymentGateway).createRefund(request);
        callOrder.verify(paymentRefundMetadataPersistenceService).saveProviderResult(request, snapshot);

        verify(paymentRefundMetadataPersistenceService, never()).prepareRefund(anyLong());
    }

    @Test
    void shouldRetrieveAndPersistLatestProviderRefundState() {
        PaymentRefundReconciliationCandidate candidate = new PaymentRefundReconciliationCandidate(
                REFUND_ID,
                PAYMENT_ID,
                PROVIDER_REFUND_ID
        );
        ProviderRefundSnapshot snapshot = createProviderSnapshot();

        when(paymentGateway.retrieveRefundSnapshot(PROVIDER_REFUND_ID))
                .thenReturn(snapshot);

        paymentRefundService.reconcileRefund(candidate);

        InOrder callOrder = inOrder(paymentGateway, paymentRefundMetadataPersistenceService);

        callOrder.verify(paymentGateway).retrieveRefundSnapshot(PROVIDER_REFUND_ID);
        callOrder.verify(paymentRefundMetadataPersistenceService).reconcileProviderResult(candidate, snapshot);
    }

    @Test
    void shouldExecutePreviouslyPreparedRefund() {
        PaymentRefundRequest request = createRefundRequest();
        ProviderRefundSnapshot snapshot = createProviderSnapshot();

        when(paymentGateway.createRefund(request))
                .thenReturn(snapshot);

        paymentRefundService.executePreparedRefund(request);

        InOrder callOrder = inOrder(paymentGateway, paymentRefundMetadataPersistenceService);

        callOrder.verify(paymentGateway).createRefund(request);
        callOrder.verify(paymentRefundMetadataPersistenceService).saveProviderResult(request, snapshot);

        verify(paymentRefundMetadataPersistenceService, never()).prepareRefund(anyLong());
    }

    @Test
    void shouldNotPersistReconciliationWhenProviderCallFails() {
        PaymentRefundReconciliationCandidate candidate = new PaymentRefundReconciliationCandidate(
                REFUND_ID,
                PAYMENT_ID,
                PROVIDER_REFUND_ID
        );
        PaymentProviderException providerException = new PaymentProviderException("Failed to retrieve refund from the payment provider");

        when(paymentGateway.retrieveRefundSnapshot(PROVIDER_REFUND_ID))
                .thenThrow(providerException);

        PaymentProviderException thrownException = assertThrows(
                PaymentProviderException.class,
                () -> paymentRefundService.reconcileRefund(candidate)
        );

        assertSame(providerException, thrownException);

        verify(paymentRefundMetadataPersistenceService, never())
                .reconcileProviderResult(any(), any());
    }

    @Test
    void shouldStopWhenRefundPreparationFails() {
        InvalidOperationException preparationException = new InvalidOperationException("Only a successful payment can be refunded");

        when(paymentRefundMetadataPersistenceService.prepareRefund(PAYMENT_ID))
                .thenThrow(preparationException);

        InvalidOperationException thrownException = assertThrows(
                InvalidOperationException.class,
                () -> paymentRefundService.refundPayment(PAYMENT_ID)
        );

        assertSame(preparationException, thrownException);

        verifyNoInteractions(paymentGateway);
        verify(paymentRefundMetadataPersistenceService, never())
                .saveProviderResult(any(PaymentRefundRequest.class), any(ProviderRefundSnapshot.class));
    }

    @Test
    void shouldNotPersistProviderResultWhenProviderCallFails() {
        PaymentRefundRequest request = createRefundRequest();
        PaymentProviderException providerException = new PaymentProviderException("Failed to create refund with the payment provider");

        when(paymentRefundMetadataPersistenceService.prepareRefund(PAYMENT_ID))
                .thenReturn(request);
        when(paymentGateway.createRefund(request))
                .thenThrow(providerException);

        PaymentProviderException thrownException = assertThrows(
                PaymentProviderException.class,
                () -> paymentRefundService.refundPayment(PAYMENT_ID)
        );

        assertSame(providerException, thrownException);

        verify(paymentRefundMetadataPersistenceService, never())
                .saveProviderResult(any(PaymentRefundRequest.class), any(ProviderRefundSnapshot.class));
    }

    @Test
    void shouldPropagateProviderResultPersistenceFailure() {
        PaymentRefundRequest request = createRefundRequest();
        ProviderRefundSnapshot snapshot = createProviderSnapshot();
        InvalidOperationException persistenceException = new InvalidOperationException("Payment is not awaiting a refund result");

        when(paymentRefundMetadataPersistenceService.prepareRefund(PAYMENT_ID))
                .thenReturn(request);
        when(paymentGateway.createRefund(request))
                .thenReturn(snapshot);
        doThrow(persistenceException)
                .when(paymentRefundMetadataPersistenceService)
                .saveProviderResult(request, snapshot);

        InvalidOperationException thrownException = assertThrows(
                InvalidOperationException.class,
                () -> paymentRefundService.refundPayment(PAYMENT_ID)
        );

        assertSame(persistenceException, thrownException);
    }

    private PaymentRefundRequest createRefundRequest() {
        return new PaymentRefundRequest(
                REFUND_ID,
                PAYMENT_ID,
                PROVIDER_PAYMENT_ID,
                new BigDecimal("120.00"),
                PaymentCurrency.EUR
        );
    }

    private ProviderRefundSnapshot createProviderSnapshot() {
        return new ProviderRefundSnapshot(
                PaymentProvider.STRIPE,
                PROVIDER_REFUND_ID,
                PROVIDER_PAYMENT_ID,
                ProviderRefundStatus.PENDING,
                12_000L,
                "eur"
        );
    }
}
