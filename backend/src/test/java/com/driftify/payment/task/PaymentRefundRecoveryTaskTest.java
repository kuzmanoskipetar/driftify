package com.driftify.payment.task;

import com.driftify.payment.config.PaymentRefundRecoveryProperties;
import com.driftify.payment.repository.PaymentRefundRepository;
import com.driftify.payment.service.PaymentRefundService;
import com.driftify.payment.service.PaymentRefundRecoveryCandidate;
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
class PaymentRefundRecoveryTaskTest {

    private static final LocalDateTime CURRENT_TIME = LocalDateTime.of(2026, 11, 23, 12, 0);

    private static final PaymentRefundRecoveryProperties RECOVERY_PROPERTIES =
            new PaymentRefundRecoveryProperties(
                    Duration.ofMinutes(5),
                    Duration.ofMinutes(5),
                    100
            );

    @Mock
    private PaymentRefundRepository paymentRefundRepository;

    @Mock
    private PaymentRefundService paymentRefundService;

    private PaymentRefundRecoveryTask paymentRefundRecoveryTask;

    @BeforeEach
    void setUp() {
        Clock clock = Clock.fixed(
                CURRENT_TIME.toInstant(ZoneOffset.UTC),
                ZoneOffset.UTC
        );

        paymentRefundRecoveryTask = new PaymentRefundRecoveryTask(
                paymentRefundRepository,
                paymentRefundService,
                RECOVERY_PROPERTIES,
                clock
        );
    }

    @Test
    void shouldProcessOneConfiguredBatchOfRecoveryCandidates() {
        PaymentRefundRecoveryCandidate firstCandidate = new PaymentRefundRecoveryCandidate(75L, 50L);
        PaymentRefundRecoveryCandidate secondCandidate = new PaymentRefundRecoveryCandidate(76L, 51L);

        when(paymentRefundRepository.findRecoveryCandidates(
                CURRENT_TIME.minus(RECOVERY_PROPERTIES.retryDelay()),
                PageRequest.of(0, RECOVERY_PROPERTIES.batchSize())
        )).thenReturn(List.of(firstCandidate, secondCandidate));

        paymentRefundRecoveryTask.recoverRequestedRefunds();

        verify(paymentRefundService).retryRefund(firstCandidate.paymentId(), firstCandidate.refundId());
        verify(paymentRefundService).retryRefund(secondCandidate.paymentId(), secondCandidate.refundId());
    }

    @Test
    void shouldContinueProcessingAfterOneCandidateFails() {
        PaymentRefundRecoveryCandidate failedCandidate = new PaymentRefundRecoveryCandidate(75L, 50L);
        PaymentRefundRecoveryCandidate successfulCandidate = new PaymentRefundRecoveryCandidate(76L, 51L);

        when(paymentRefundRepository.findRecoveryCandidates(
                CURRENT_TIME.minus(RECOVERY_PROPERTIES.retryDelay()),
                PageRequest.of(0, RECOVERY_PROPERTIES.batchSize())
        )).thenReturn(List.of(failedCandidate, successfulCandidate));
        doThrow(new RuntimeException("Stripe unavailable"))
                .when(paymentRefundService)
                .retryRefund(failedCandidate.paymentId(), failedCandidate.refundId());

        paymentRefundRecoveryTask.recoverRequestedRefunds();

        verify(paymentRefundService).retryRefund(failedCandidate.paymentId(), failedCandidate.refundId());
        verify(paymentRefundService).retryRefund(successfulCandidate.paymentId(), successfulCandidate.refundId());
    }

    @Test
    void shouldNotCallRefundServiceWhenCandidatesDoNotExist() {
        when(paymentRefundRepository.findRecoveryCandidates(
                CURRENT_TIME.minus(RECOVERY_PROPERTIES.retryDelay()),
                PageRequest.of(0, RECOVERY_PROPERTIES.batchSize())
        )).thenReturn(List.of());

        paymentRefundRecoveryTask.recoverRequestedRefunds();

        verifyNoInteractions(paymentRefundService);
    }
}
