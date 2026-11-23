package com.driftify.task;

import com.driftify.config.PaymentRefundRecoveryProperties;
import com.driftify.repository.PaymentRefundRepository;
import com.driftify.service.PaymentRefundService;
import com.driftify.service.payment.PaymentRefundRecoveryCandidate;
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

        candidates.forEach(this::recoverCandidate);
    }

    private void recoverCandidate(PaymentRefundRecoveryCandidate candidate) {
        try {
            paymentRefundService.retryRefund(candidate.paymentId(), candidate.refundId());
        } catch (RuntimeException exception) {
            log.error(
                    "Failed to recover requested payment refund with ID: {}",
                    candidate.refundId(),
                    exception
            );
        }
    }
}
