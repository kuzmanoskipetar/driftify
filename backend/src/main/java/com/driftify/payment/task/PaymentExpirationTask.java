package com.driftify.payment.task;

import com.driftify.payment.config.PaymentExpirationProperties;
import com.driftify.payment.repository.PaymentRepository;
import com.driftify.payment.service.PaymentExpirationService;
import com.driftify.payment.service.PaymentExpirationCandidate;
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
public class PaymentExpirationTask {

    private final PaymentRepository paymentRepository;
    private final PaymentExpirationService paymentExpirationService;
    private final PaymentExpirationProperties expirationProperties;
    private final Clock clock;

    @Scheduled(fixedDelayString = "${application.payment.expiration.check-interval}")
    public void expireOverduePayments() {
        LocalDateTime expirationTime = LocalDateTime.now(clock);

        PageRequest batchLimit = PageRequest.of(
                0,
                expirationProperties.batchSize()
        );

        List<PaymentExpirationCandidate> candidates = paymentRepository.findExpirationCandidates(
                expirationTime,
                batchLimit
        );

        if (candidates.isEmpty()) {
            log.debug("Payment expiration completed: no eligible payments found");
            return;
        }

        int expiredCount = 0;
        int skippedCount = 0;
        int failedCount = 0;

        for (PaymentExpirationCandidate candidate : candidates) {
            ExpirationOutcome outcome = expireCandidate(candidate);

            switch (outcome) {
                case EXPIRED -> expiredCount++;
                case SKIPPED -> skippedCount++;
                case FAILED -> failedCount++;
            }
        }

        log.info(
                "Payment expiration completed: candidates={}, expired={}, skipped={}, failed={}",
                candidates.size(),
                expiredCount,
                skippedCount,
                failedCount
        );
    }

    private ExpirationOutcome expireCandidate(PaymentExpirationCandidate candidate) {
        try {
            boolean expired = paymentExpirationService.expirePayment(candidate);

            return expired
                    ? ExpirationOutcome.EXPIRED
                    : ExpirationOutcome.SKIPPED;
        } catch (RuntimeException exception) {
            log.error(
                    "Failed to expire overdue payment with ID: {}",
                    candidate.paymentId(),
                    exception
            );

            return ExpirationOutcome.FAILED;
        }
    }

    private enum ExpirationOutcome {
        EXPIRED,
        SKIPPED,
        FAILED
    }
}
