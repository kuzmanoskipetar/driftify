package com.driftify.payment.stripe.gateway;

import com.driftify.payment.exception.PaymentProviderException;
import com.driftify.payment.gateway.CreatedPaymentIntent;
import com.driftify.payment.gateway.PaymentGateway;
import com.driftify.payment.gateway.PaymentIntentRequest;
import com.driftify.payment.gateway.PaymentRefundRequest;
import com.driftify.payment.gateway.ProviderPaymentSnapshot;
import com.driftify.payment.gateway.ProviderPaymentStatus;
import com.driftify.payment.gateway.ProviderRefundSnapshot;
import com.driftify.payment.gateway.ProviderRefundStatus;
import com.driftify.payment.model.enumeration.PaymentProvider;
import com.stripe.StripeClient;
import com.stripe.exception.StripeException;
import com.stripe.model.PaymentIntent;
import com.stripe.model.Refund;
import com.stripe.net.RequestOptions;
import com.stripe.param.PaymentIntentCreateParams;
import com.stripe.param.RefundCreateParams;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.util.Locale;

@Service
@RequiredArgsConstructor
public class StripePaymentGateway implements PaymentGateway {

    private static final int MINOR_UNIT_SCALE = 2;
    private static final String PAYMENT_INTENT_IDEMPOTENCY_KEY_PREFIX = "driftify-payment-intent-";
    private static final String REFUND_IDEMPOTENCY_KEY_PREFIX = "driftify-payment-refund-";

    private final StripeClient stripeClient;

    @Override
    public CreatedPaymentIntent createPaymentIntent(PaymentIntentRequest request) {
        PaymentIntentCreateParams parameters = buildPaymentIntentParameters(request);

        RequestOptions requestOptions = RequestOptions.builder()
                .setIdempotencyKey(PAYMENT_INTENT_IDEMPOTENCY_KEY_PREFIX + request.paymentId())
                .build();

        PaymentIntent paymentIntent;

        try {
            paymentIntent = stripeClient
                    .v1()
                    .paymentIntents()
                    .create(parameters, requestOptions);
        } catch (StripeException exception) {
            throw new PaymentProviderException("Failed to create payment with the payment provider", exception);
        }

        return mapCreatedPaymentIntent(paymentIntent);
    }

    @Override
    public CreatedPaymentIntent retrievePaymentIntent(String providerPaymentId) {
        PaymentIntent paymentIntent;

        try {
            paymentIntent = stripeClient
                    .v1()
                    .paymentIntents()
                    .retrieve(providerPaymentId);
        } catch (StripeException exception) {
            throw new PaymentProviderException("Failed to retrieve payment from the payment provider", exception);
        }

        return mapCreatedPaymentIntent(paymentIntent);
    }

    @Override
    public ProviderPaymentSnapshot retrievePaymentSnapshot(String providerPaymentId) {
        PaymentIntent paymentIntent;

        try {
            paymentIntent = stripeClient
                    .v1()
                    .paymentIntents()
                    .retrieve(providerPaymentId);
        } catch (StripeException exception) {
            throw new PaymentProviderException("Failed to retrieve payment state from the payment provider", exception);
        }

        return mapProviderPaymentSnapshot(paymentIntent, providerPaymentId);
    }

    @Override
    public ProviderPaymentSnapshot cancelPaymentIntent(String providerPaymentId) {
        PaymentIntent paymentIntent;

        try {
            paymentIntent = stripeClient
                    .v1()
                    .paymentIntents()
                    .cancel(providerPaymentId);
        } catch (StripeException exception) {
            throw new PaymentProviderException("Failed to cancel payment with the payment provider", exception);
        }

        return mapProviderPaymentSnapshot(paymentIntent, providerPaymentId);
    }

    @Override
    public ProviderRefundSnapshot createRefund(PaymentRefundRequest request) {
        long amountInMinorUnits = toMinorUnits(
                request.amount(),
                "Refund amount cannot be represented in the currency's minor unit"
        );

        RefundCreateParams parameters = RefundCreateParams.builder()
                .setPaymentIntent(request.providerPaymentId())
                .setAmount(amountInMinorUnits)
                .putMetadata("driftify_refund_id", request.refundId().toString())
                .putMetadata("driftify_payment_id", request.paymentId().toString())
                .build();

        RequestOptions requestOptions = RequestOptions.builder()
                .setIdempotencyKey(REFUND_IDEMPOTENCY_KEY_PREFIX + request.refundId())
                .build();

        Refund refund;

        try {
            refund = stripeClient
                    .v1()
                    .refunds()
                    .create(parameters, requestOptions);
        } catch (StripeException exception) {
            throw new PaymentProviderException("Failed to create refund with the payment provider", exception);
        }

        ProviderRefundSnapshot snapshot = mapProviderRefundSnapshot(refund);

        validateCreatedRefund(snapshot, request, amountInMinorUnits);

        return snapshot;
    }

    @Override
    public ProviderRefundSnapshot retrieveRefundSnapshot(String providerRefundId) {
        Refund refund;

        try {
            refund = stripeClient
                    .v1()
                    .refunds()
                    .retrieve(providerRefundId);
        } catch (StripeException exception) {
            throw new PaymentProviderException("Failed to retrieve refund from the payment provider", exception);
        }

        ProviderRefundSnapshot snapshot = mapProviderRefundSnapshot(refund);

        if (!snapshot.providerRefundId().equals(providerRefundId)) {
            throw new PaymentProviderException("Payment provider returned an unexpected refund");
        }

        return snapshot;
    }

    private PaymentIntentCreateParams buildPaymentIntentParameters(PaymentIntentRequest request) {
        PaymentIntentCreateParams.AutomaticPaymentMethods paymentMethods =
                PaymentIntentCreateParams.AutomaticPaymentMethods
                        .builder()
                        .setEnabled(true)
                        .build();

        return PaymentIntentCreateParams.builder()
                .setAmount(toMinorUnits(
                        request.amount(),
                        "Payment amount cannot be represented in the currency's minor unit"
                ))
                .setCurrency(
                        request.currency()
                                .name()
                                .toLowerCase(Locale.ROOT)
                )
                .setDescription("Driftify rental " + request.rentalId())
                .putMetadata("driftify_payment_id", request.paymentId().toString())
                .putMetadata("driftify_rental_id", request.rentalId().toString())
                .setAutomaticPaymentMethods(paymentMethods)
                .build();
    }

    private long toMinorUnits(BigDecimal amount, String invalidAmountMessage) {
        try {
            return amount
                    .movePointRight(MINOR_UNIT_SCALE)
                    .longValueExact();
        } catch (ArithmeticException exception) {
            throw new PaymentProviderException(invalidAmountMessage, exception);
        }
    }

    private CreatedPaymentIntent mapCreatedPaymentIntent(PaymentIntent paymentIntent) {
        return new CreatedPaymentIntent(
                PaymentProvider.STRIPE,
                getRequiredValue(paymentIntent.getId(), "payment intent ID"),
                getRequiredValue(paymentIntent.getClientSecret(), "client secret")
        );
    }

    private ProviderPaymentSnapshot mapProviderPaymentSnapshot(PaymentIntent paymentIntent, String expectedPaymentId) {
        String returnedPaymentId = getRequiredValue(paymentIntent.getId(), "payment intent ID");

        if (!returnedPaymentId.equals(expectedPaymentId)) {
            throw new PaymentProviderException("Payment provider returned an unexpected payment intent");
        }

        return new ProviderPaymentSnapshot(
                PaymentProvider.STRIPE,
                returnedPaymentId,
                mapProviderPaymentStatus(paymentIntent.getStatus()),
                getRequiredNonNegativeAmount(paymentIntent.getAmount(), "payment amount"),
                getRequiredNonNegativeAmount(paymentIntent.getAmountReceived(), "received payment amount"),
                getRequiredValue(paymentIntent.getCurrency(), "currency").toLowerCase(Locale.ROOT)
        );
    }

    private ProviderPaymentStatus mapProviderPaymentStatus(String status) {
        String requiredStatus = getRequiredValue(status, "payment status");

        return switch (requiredStatus) {
            case "requires_payment_method" -> ProviderPaymentStatus.AWAITING_PAYMENT_METHOD;
            case "requires_confirmation" -> ProviderPaymentStatus.AWAITING_CONFIRMATION;
            case "requires_action" -> ProviderPaymentStatus.AWAITING_CUSTOMER_ACTION;
            case "processing" -> ProviderPaymentStatus.PROCESSING;
            case "requires_capture" -> ProviderPaymentStatus.AUTHORIZED;
            case "succeeded" -> ProviderPaymentStatus.SUCCEEDED;
            case "canceled" -> ProviderPaymentStatus.CANCELLED;
            default -> throw new PaymentProviderException("Payment provider returned an unsupported payment status");
        };
    }

    private ProviderRefundSnapshot mapProviderRefundSnapshot(Refund refund) {
        return new ProviderRefundSnapshot(
                PaymentProvider.STRIPE,
                getRequiredValue(refund.getId(), "refund ID"),
                getRequiredValue(refund.getPaymentIntent(), "refund payment intent ID"),
                mapProviderRefundStatus(refund.getStatus()),
                getRequiredNonNegativeAmount(refund.getAmount(), "refund amount"),
                getRequiredValue(refund.getCurrency(), "refund currency").toLowerCase(Locale.ROOT)
        );
    }

    private ProviderRefundStatus mapProviderRefundStatus(String status) {
        String requiredStatus = getRequiredValue(status, "refund status");

        return switch (requiredStatus) {
            case "pending" -> ProviderRefundStatus.PENDING;
            case "requires_action" -> ProviderRefundStatus.REQUIRES_ACTION;
            case "succeeded" -> ProviderRefundStatus.SUCCEEDED;
            case "failed" -> ProviderRefundStatus.FAILED;
            case "canceled" -> ProviderRefundStatus.CANCELLED;
            default -> throw new PaymentProviderException("Payment provider returned an unsupported refund status");
        };
    }

    private void validateCreatedRefund(ProviderRefundSnapshot snapshot, PaymentRefundRequest request, long expectedAmountInMinorUnits) {
        if (!snapshot.providerPaymentId().equals(request.providerPaymentId())) {
            throw new PaymentProviderException("Payment provider returned a refund for an unexpected payment");
        }

        if (snapshot.amountInMinorUnits() != expectedAmountInMinorUnits) {
            throw new PaymentProviderException("Payment provider returned an unexpected refund amount");
        }

        if (!snapshot.currency().equalsIgnoreCase(request.currency().name())) {
            throw new PaymentProviderException("Payment provider returned an unexpected refund currency");
        }
    }

    private long getRequiredNonNegativeAmount(Long amount, String fieldName) {
        if (amount == null || amount < 0) {
            throw new PaymentProviderException("Payment provider response contains an invalid " + fieldName);
        }

        return amount;
    }

    private String getRequiredValue(String value, String fieldName) {
        if (value != null && !value.isBlank()) {
            return value;
        }

        throw new PaymentProviderException("Payment provider response is missing " + fieldName);
    }
}
