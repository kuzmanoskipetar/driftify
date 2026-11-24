package com.driftify.task;

import com.driftify.config.PaymentCancellationRecoveryProperties;
import com.driftify.repository.PaymentRepository;
import com.driftify.service.PaymentCancellationService;
import com.driftify.service.payment.PaymentCancellationCandidate;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.PageRequest;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.Clock;
import java.time.LocalDateTime;
import java.util.List;

@Slf4j
@Component
@RequiredArgsConstructor
public class PaymentCancellationRecoveryTask {

    private final PaymentRepository paymentRepository;
    private final PaymentCancellationService paymentCancellationService;
    private final PaymentCancellationRecoveryProperties recoveryProperties;
    private final Clock clock;

    @Scheduled(fixedDelayString = "${application.payment.cancellation-recovery.check-interval}")
    public void recoverProviderCancellations() {
        LocalDateTime recoveryCutoff = LocalDateTime.now(clock)
                .minus(recoveryProperties.retryDelay());

        PageRequest batchLimit = PageRequest.of(0, recoveryProperties.batchSize());

        List<PaymentCancellationCandidate> candidates = paymentRepository
                .findProviderCancellationCandidates(recoveryCutoff, batchLimit);

        candidates.forEach(this::recoverCandidate);
    }

    private void recoverCandidate(PaymentCancellationCandidate candidate) {
        try {
            paymentCancellationService.cancelProviderPayment(candidate);
        } catch (RuntimeException exception) {
            log.error(
                    "Failed to recover provider cancellation for payment with ID: {}",
                    candidate.paymentId(),
                    exception
            );
        }
    }
}
