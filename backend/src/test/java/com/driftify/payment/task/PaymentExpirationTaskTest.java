package com.driftify.payment.task;

import com.driftify.payment.config.PaymentExpirationProperties;
import com.driftify.payment.model.enumeration.PaymentProvider;
import com.driftify.payment.repository.PaymentRepository;
import com.driftify.payment.service.PaymentExpirationService;
import com.driftify.payment.service.PaymentExpirationCandidate;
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
class PaymentExpirationTaskTest {

    private static final LocalDateTime CURRENT_TIME = LocalDateTime.of(2026, 11, 20, 12, 0);

    private static final PaymentExpirationProperties EXPIRATION_PROPERTIES =
            new PaymentExpirationProperties(Duration.ofMinutes(5), 100);

    @Mock
    private PaymentRepository paymentRepository;

    @Mock
    private PaymentExpirationService paymentExpirationService;

    private PaymentExpirationTask paymentExpirationTask;

    @BeforeEach
    void setUp() {
        Clock clock = Clock.fixed(
                CURRENT_TIME.toInstant(ZoneOffset.UTC),
                ZoneOffset.UTC
        );

        paymentExpirationTask = new PaymentExpirationTask(
                paymentRepository,
                paymentExpirationService,
                EXPIRATION_PROPERTIES,
                clock
        );
    }

    @Test
    void shouldProcessOneConfiguredBatchOfExpirationCandidates() {
        PaymentExpirationCandidate firstCandidate = createCandidate(50L, 100L);
        PaymentExpirationCandidate secondCandidate = createCandidate(51L, 101L);

        when(paymentRepository.findExpirationCandidates(
                CURRENT_TIME,
                PageRequest.of(0, EXPIRATION_PROPERTIES.batchSize())
        )).thenReturn(List.of(firstCandidate, secondCandidate));

        paymentExpirationTask.expireOverduePayments();

        verify(paymentExpirationService).expirePayment(firstCandidate);
        verify(paymentExpirationService).expirePayment(secondCandidate);
    }

    @Test
    void shouldContinueProcessingAfterOneCandidateFails() {
        PaymentExpirationCandidate failedCandidate = createCandidate(50L, 100L);
        PaymentExpirationCandidate successfulCandidate = createCandidate(51L, 101L);

        when(paymentRepository.findExpirationCandidates(
                CURRENT_TIME,
                PageRequest.of(0, EXPIRATION_PROPERTIES.batchSize())
        )).thenReturn(List.of(failedCandidate, successfulCandidate));
        when(paymentExpirationService.expirePayment(failedCandidate))
                .thenThrow(new RuntimeException("Stripe unavailable"));

        paymentExpirationTask.expireOverduePayments();

        verify(paymentExpirationService).expirePayment(failedCandidate);
        verify(paymentExpirationService).expirePayment(successfulCandidate);
    }

    @Test
    void shouldNotCallExpirationServiceWhenCandidatesDoNotExist() {
        when(paymentRepository.findExpirationCandidates(
                CURRENT_TIME,
                PageRequest.of(0, EXPIRATION_PROPERTIES.batchSize())
        )).thenReturn(List.of());

        paymentExpirationTask.expireOverduePayments();

        verifyNoInteractions(paymentExpirationService);
    }

    private PaymentExpirationCandidate createCandidate(Long paymentId, Long rentalId) {
        return new PaymentExpirationCandidate(
                paymentId,
                rentalId,
                150L,
                PaymentProvider.STRIPE,
                "pi_driftify_" + paymentId
        );
    }
}
