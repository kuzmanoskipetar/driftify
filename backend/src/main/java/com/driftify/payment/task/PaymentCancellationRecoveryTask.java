package com.driftify.payment.task;

import com.driftify.payment.config.PaymentCancellationRecoveryProperties;
import com.driftify.payment.repository.PaymentRepository;
import com.driftify.payment.service.PaymentCancellationService;
import com.driftify.payment.service.PaymentCancellationCandidate;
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

        if (candidates.isEmpty()) {
            log.debug("Provider payment cancellation recovery completed: no eligible payments found");
            return;
        }

        int recoveredCount = 0;
        int failedCount = 0;

        for (PaymentCancellationCandidate candidate : candidates) {
            if (recoverCandidate(candidate)) {
                recoveredCount++;
            } else {
                failedCount++;
            }
        }

        log.info(
                "Provider payment cancellation recovery completed: candidates={}, recovered={}, failed={}",
                candidates.size(),
                recoveredCount,
                failedCount
        );
    }

    private boolean recoverCandidate(PaymentCancellationCandidate candidate) {
        try {
            paymentCancellationService.cancelProviderPayment(candidate);

            return true;
        } catch (RuntimeException exception) {
            log.error(
                    "Failed to recover provider cancellation for payment with ID: {}",
                    candidate.paymentId(),
                    exception
            );

            return false;
        }
    }
}
