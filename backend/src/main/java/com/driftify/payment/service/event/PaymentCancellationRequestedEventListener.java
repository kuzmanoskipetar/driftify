package com.driftify.payment.service.event;

import com.driftify.payment.service.PaymentCancellationService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

@Slf4j
@Component
@RequiredArgsConstructor
public class PaymentCancellationRequestedEventListener {

    private final PaymentCancellationService paymentCancellationService;

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void handleCancellationRequest(PaymentCancellationRequestedEvent event) {
        try {
            paymentCancellationService.cancelProviderPayment(event.candidate());
        } catch (RuntimeException exception) {
            log.error(
                    "Failed to cancel provider payment with local ID: {}",
                    event.candidate().paymentId(),
                    exception
            );
        }
    }
}
