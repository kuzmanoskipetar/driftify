package com.driftify.task;

import com.driftify.config.PaymentExpirationProperties;
import com.driftify.repository.PaymentRepository;
import com.driftify.service.PaymentExpirationService;
import com.driftify.service.payment.PaymentExpirationCandidate;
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

        candidates.forEach(this::expireCandidate);
    }

    private void expireCandidate(PaymentExpirationCandidate candidate) {
        try {
            paymentExpirationService.expirePayment(candidate);
        } catch (RuntimeException exception) {
            log.error(
                    "Failed to expire overdue payment with ID: {}",
                    candidate.paymentId(),
                    exception
            );
        }
    }
}
