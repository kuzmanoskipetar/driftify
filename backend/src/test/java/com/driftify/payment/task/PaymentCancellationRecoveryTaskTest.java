package com.driftify.payment.task;

import com.driftify.payment.config.PaymentCancellationRecoveryProperties;
import com.driftify.payment.model.enumeration.PaymentProvider;
import com.driftify.payment.repository.PaymentRepository;
import com.driftify.payment.service.PaymentCancellationService;
import com.driftify.payment.service.PaymentCancellationCandidate;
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
class PaymentCancellationRecoveryTaskTest {

    private static final LocalDateTime CURRENT_TIME = LocalDateTime.of(2026, 11, 24, 12, 0);

    private static final PaymentCancellationRecoveryProperties RECOVERY_PROPERTIES =
            new PaymentCancellationRecoveryProperties(
                    Duration.ofMinutes(5),
                    Duration.ofMinutes(5),
                    100
            );

    @Mock
    private PaymentRepository paymentRepository;

    @Mock
    private PaymentCancellationService paymentCancellationService;

    private PaymentCancellationRecoveryTask recoveryTask;

    @BeforeEach
    void setUp() {
        Clock clock = Clock.fixed(
                CURRENT_TIME.toInstant(ZoneOffset.UTC),
                ZoneOffset.UTC
        );

        recoveryTask = new PaymentCancellationRecoveryTask(
                paymentRepository,
                paymentCancellationService,
                RECOVERY_PROPERTIES,
                clock
        );
    }

    @Test
    void shouldProcessConfiguredBatchOfCancellationCandidates() {
        PaymentCancellationCandidate candidate = new PaymentCancellationCandidate(
                50L,
                PaymentProvider.STRIPE,
                "pi_cancel_test"
        );

        when(paymentRepository.findProviderCancellationCandidates(
                CURRENT_TIME.minus(RECOVERY_PROPERTIES.retryDelay()),
                PageRequest.of(0, RECOVERY_PROPERTIES.batchSize())
        )).thenReturn(List.of(candidate));

        recoveryTask.recoverProviderCancellations();

        verify(paymentCancellationService).cancelProviderPayment(candidate);
    }

    @Test
    void shouldNotCallCancellationServiceWithoutCandidates() {
        when(paymentRepository.findProviderCancellationCandidates(
                CURRENT_TIME.minus(RECOVERY_PROPERTIES.retryDelay()),
                PageRequest.of(0, RECOVERY_PROPERTIES.batchSize())
        )).thenReturn(List.of());

        recoveryTask.recoverProviderCancellations();

        verifyNoInteractions(paymentCancellationService);
    }
}
