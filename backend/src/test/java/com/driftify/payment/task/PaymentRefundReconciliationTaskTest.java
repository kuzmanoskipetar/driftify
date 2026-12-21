package com.driftify.payment.task;

import com.driftify.payment.config.PaymentRefundReconciliationProperties;
import com.driftify.payment.repository.PaymentRefundRepository;
import com.driftify.payment.service.PaymentRefundService;
import com.driftify.payment.service.PaymentRefundReconciliationCandidate;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.PageRequest;

import java.time.Clock;
import java.time.Duration;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.List;

import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class PaymentRefundReconciliationTaskTest {

    private static final LocalDateTime CURRENT_TIME = LocalDateTime.of(2026, 11, 23, 12, 0);

    private static final PaymentRefundReconciliationProperties RECONCILIATION_PROPERTIES =
            new PaymentRefundReconciliationProperties(
                    Duration.ofMinutes(5),
                    Duration.ofMinutes(5),
                    100
            );

    @Mock
    private PaymentRefundRepository paymentRefundRepository;

    @Mock
    private PaymentRefundService paymentRefundService;

    private PaymentRefundReconciliationTask paymentRefundReconciliationTask;

    @BeforeEach
    void setUp() {
        Clock clock = Clock.fixed(
                CURRENT_TIME.toInstant(ZoneOffset.UTC),
                ZoneOffset.UTC
        );

        paymentRefundReconciliationTask = new PaymentRefundReconciliationTask(
                paymentRefundRepository,
                paymentRefundService,
                RECONCILIATION_PROPERTIES,
                clock
        );
    }

    @Test
    void shouldProcessOneConfiguredBatchOfReconciliationCandidates() {
        PaymentRefundReconciliationCandidate firstCandidate = createCandidate(75L, 50L, "re_first");
        PaymentRefundReconciliationCandidate secondCandidate = createCandidate(76L, 51L, "re_second");

        when(paymentRefundRepository.findReconciliationCandidates(
                CURRENT_TIME.minus(RECONCILIATION_PROPERTIES.retryDelay()),
                PageRequest.of(0, RECONCILIATION_PROPERTIES.batchSize())
        )).thenReturn(List.of(firstCandidate, secondCandidate));

        paymentRefundReconciliationTask.reconcilePendingRefunds();

        verify(paymentRefundService).reconcileRefund(firstCandidate);
        verify(paymentRefundService).reconcileRefund(secondCandidate);
    }

    @Test
    void shouldContinueProcessingAfterOneCandidateFails() {
        PaymentRefundReconciliationCandidate failedCandidate = createCandidate(75L, 50L, "re_first");
        PaymentRefundReconciliationCandidate successfulCandidate = createCandidate(76L, 51L, "re_second");

        when(paymentRefundRepository.findReconciliationCandidates(
                CURRENT_TIME.minus(RECONCILIATION_PROPERTIES.retryDelay()),
                PageRequest.of(0, RECONCILIATION_PROPERTIES.batchSize())
        )).thenReturn(List.of(failedCandidate, successfulCandidate));
        doThrow(new RuntimeException("Stripe unavailable"))
                .when(paymentRefundService)
                .reconcileRefund(failedCandidate);

        paymentRefundReconciliationTask.reconcilePendingRefunds();

        verify(paymentRefundService).reconcileRefund(failedCandidate);
        verify(paymentRefundService).reconcileRefund(successfulCandidate);
    }

    @Test
    void shouldNotCallRefundServiceWhenCandidatesDoNotExist() {
        when(paymentRefundRepository.findReconciliationCandidates(
                CURRENT_TIME.minus(RECONCILIATION_PROPERTIES.retryDelay()),
                PageRequest.of(0, RECONCILIATION_PROPERTIES.batchSize())
        )).thenReturn(List.of());

        paymentRefundReconciliationTask.reconcilePendingRefunds();

        verifyNoInteractions(paymentRefundService);
    }

    private PaymentRefundReconciliationCandidate createCandidate(
            Long refundId,
            Long paymentId,
            String providerRefundId
    ) {
        return new PaymentRefundReconciliationCandidate(
                refundId,
                paymentId,
                providerRefundId
        );
    }
}
