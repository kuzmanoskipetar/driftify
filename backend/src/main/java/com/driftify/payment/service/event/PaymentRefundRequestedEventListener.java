package com.driftify.payment.service.event;

import com.driftify.payment.service.PaymentRefundService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

@Slf4j
@Component
@RequiredArgsConstructor
public class PaymentRefundRequestedEventListener {

    private final PaymentRefundService paymentRefundService;

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void handleRefundRequest(PaymentRefundRequestedEvent event) {
        try {
            paymentRefundService.executePreparedRefund(event.request());
        } catch (RuntimeException exception) {
            log.error(
                    "Failed to execute prepared payment refund with ID: {}",
                    event.request().refundId(),
                    exception
            );
        }
    }
}
