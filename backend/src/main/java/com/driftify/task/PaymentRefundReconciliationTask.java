package com.driftify.task;

import com.driftify.config.PaymentRefundReconciliationProperties;
import com.driftify.repository.PaymentRefundRepository;
import com.driftify.service.PaymentRefundService;
import com.driftify.service.payment.PaymentRefundReconciliationCandidate;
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
public class PaymentRefundReconciliationTask {

    private final PaymentRefundRepository paymentRefundRepository;
    private final PaymentRefundService paymentRefundService;
    private final PaymentRefundReconciliationProperties reconciliationProperties;
    private final Clock clock;

    @Scheduled(fixedDelayString = "${application.payment.refund-reconciliation.check-interval}")
    public void reconcilePendingRefunds() {
        LocalDateTime reconciliationCutoff = LocalDateTime.now(clock)
                .minus(reconciliationProperties.retryDelay());

        PageRequest batchLimit = PageRequest.of(0, reconciliationProperties.batchSize());

        List<PaymentRefundReconciliationCandidate> candidates = paymentRefundRepository
                .findReconciliationCandidates(reconciliationCutoff, batchLimit);

        candidates.forEach(this::reconcileCandidate);
    }

    private void reconcileCandidate(PaymentRefundReconciliationCandidate candidate) {
        try {
            paymentRefundService.reconcileRefund(candidate);
        } catch (RuntimeException exception) {
            log.error(
                    "Failed to reconcile payment refund with ID: {}",
                    candidate.refundId(),
                    exception
            );
        }
    }
}
