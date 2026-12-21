package com.driftify.payment.task;

import com.driftify.payment.config.PaymentRefundRecoveryProperties;
import com.driftify.payment.repository.PaymentRefundRepository;
import com.driftify.payment.service.PaymentRefundService;
import com.driftify.payment.service.PaymentRefundRecoveryCandidate;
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
public class PaymentRefundRecoveryTask {

    private final PaymentRefundRepository paymentRefundRepository;
    private final PaymentRefundService paymentRefundService;
    private final PaymentRefundRecoveryProperties recoveryProperties;
    private final Clock clock;

    @Scheduled(fixedDelayString = "${application.payment.refund-recovery.check-interval}")
    public void recoverRequestedRefunds() {
        LocalDateTime recoveryCutoff = LocalDateTime.now(clock)
                .minus(recoveryProperties.retryDelay());

        PageRequest batchLimit = PageRequest.of(0, recoveryProperties.batchSize());

        List<PaymentRefundRecoveryCandidate> candidates = paymentRefundRepository.findRecoveryCandidates(recoveryCutoff, batchLimit);

        if (candidates.isEmpty()) {
            log.debug("Payment refund recovery completed: no eligible refunds found");
            return;
        }

        int recoveredCount = 0;
        int failedCount = 0;

        for (PaymentRefundRecoveryCandidate candidate : candidates) {
            if (recoverCandidate(candidate)) {
                recoveredCount++;
            } else {
                failedCount++;
            }
        }

        log.info(
                "Payment refund recovery completed: candidates={}, recovered={}, failed={}",
                candidates.size(),
                recoveredCount,
                failedCount
        );
    }

    private boolean recoverCandidate(PaymentRefundRecoveryCandidate candidate) {
        try {
            paymentRefundService.retryRefund(candidate.paymentId(), candidate.refundId());

            return true;
        } catch (RuntimeException exception) {
            log.error(
                    "Failed to recover requested payment refund with ID: {}",
                    candidate.refundId(),
                    exception
            );

            return false;
        }
    }
}
