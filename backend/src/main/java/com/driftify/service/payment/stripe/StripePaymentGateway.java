package com.driftify.service.payment.stripe;

import com.driftify.exception.PaymentProviderException;
import com.driftify.model.enumeration.PaymentProvider;
import com.driftify.service.payment.CreatedPaymentIntent;
import com.driftify.service.payment.PaymentGateway;
import com.driftify.service.payment.PaymentIntentRequest;
import com.stripe.StripeClient;
import com.stripe.exception.StripeException;
import com.stripe.model.PaymentIntent;
import com.stripe.net.RequestOptions;
import com.stripe.param.PaymentIntentCreateParams;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.Locale;

@Service
@RequiredArgsConstructor
public class StripePaymentGateway implements PaymentGateway {

    private static final int MINOR_UNIT_SCALE = 2;
    private static final String IDEMPOTENCY_KEY_PREFIX = "driftify-payment-intent-";

    private final StripeClient stripeClient;

    @Override
    public CreatedPaymentIntent createPaymentIntent(PaymentIntentRequest request) {
        PaymentIntentCreateParams parameters = buildPaymentIntentParameters(request);

        RequestOptions requestOptions = RequestOptions.builder()
                .setIdempotencyKey(IDEMPOTENCY_KEY_PREFIX + request.paymentId())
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

    private PaymentIntentCreateParams buildPaymentIntentParameters(PaymentIntentRequest request) {
        PaymentIntentCreateParams.AutomaticPaymentMethods paymentMethods =
                PaymentIntentCreateParams.AutomaticPaymentMethods
                        .builder()
                        .setEnabled(true)
                        .build();

        return PaymentIntentCreateParams.builder()
                .setAmount(toMinorUnits(request))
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

    private long toMinorUnits(PaymentIntentRequest request) {
        try {
            return request.amount()
                    .movePointRight(MINOR_UNIT_SCALE)
                    .longValueExact();
        } catch (ArithmeticException exception) {
            throw new PaymentProviderException("Payment amount cannot be represented in the currency's minor unit", exception);
        }
    }

    private CreatedPaymentIntent mapCreatedPaymentIntent(PaymentIntent paymentIntent) {
        return new CreatedPaymentIntent(
                PaymentProvider.STRIPE,
                getRequiredValue(paymentIntent.getId(), "payment intent ID"),
                getRequiredValue(paymentIntent.getClientSecret(), "client secret")
        );
    }

    private String getRequiredValue(String value, String fieldName) {
        if (value != null && !value.isBlank()) {
            return value;
        }

        throw new PaymentProviderException("Payment provider response is missing " + fieldName);
    }
}