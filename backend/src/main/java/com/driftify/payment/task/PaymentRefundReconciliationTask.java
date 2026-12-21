package com.driftify.payment.task;

import com.driftify.payment.config.PaymentRefundReconciliationProperties;
import com.driftify.payment.repository.PaymentRefundRepository;
import com.driftify.payment.service.PaymentRefundService;
import com.driftify.payment.service.PaymentRefundReconciliationCandidate;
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

        if (candidates.isEmpty()) {
            log.debug("Payment refund reconciliation completed: no eligible refunds found");
            return;
        }

        int reconciledCount = 0;
        int failedCount = 0;

        for (PaymentRefundReconciliationCandidate candidate : candidates) {
            if (reconcileCandidate(candidate)) {
                reconciledCount++;
            } else {
                failedCount++;
            }
        }

        log.info(
                "Payment refund reconciliation completed: candidates={}, reconciled={}, failed={}",
                candidates.size(),
                reconciledCount,
                failedCount
        );
    }

    private boolean reconcileCandidate(PaymentRefundReconciliationCandidate candidate) {
        try {
            paymentRefundService.reconcileRefund(candidate);

            return true;
        } catch (RuntimeException exception) {
            log.error(
                    "Failed to reconcile payment refund with ID: {}",
                    candidate.refundId(),
                    exception
            );

            return false;
        }
    }
}
