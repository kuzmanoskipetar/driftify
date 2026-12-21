package com.driftify.payment.stripe.gateway;

import com.driftify.payment.stripe.config.StripeProperties;
import com.driftify.payment.exception.InvalidPaymentWebhookException;
import com.driftify.payment.exception.PaymentProviderException;
import com.driftify.payment.model.enumeration.PaymentProvider;
import com.driftify.payment.gateway.PaymentWebhookEvent;
import com.driftify.payment.gateway.PaymentWebhookEventType;
import com.driftify.payment.gateway.PaymentWebhookVerifier;
import com.google.gson.JsonSyntaxException;
import com.stripe.exception.SignatureVerificationException;
import com.stripe.model.Event;
import com.stripe.model.PaymentIntent;
import com.stripe.model.StripeObject;
import com.stripe.net.Webhook;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.util.Optional;

@Service
@RequiredArgsConstructor
public class StripePaymentWebhookVerifier implements PaymentWebhookVerifier {

    private final StripeProperties stripeProperties;

    @Override
    public Optional<PaymentWebhookEvent> verifyAndParse(String payload, String signature) {
        Event event = verifyAndConstructEvent(payload, signature);

        Optional<PaymentWebhookEventType> eventType = mapEventType(event.getType());

        if (eventType.isEmpty()) {
            return Optional.empty();
        }

        PaymentIntent paymentIntent = extractPaymentIntent(event);

        return Optional.of(new PaymentWebhookEvent(
                getRequiredValue(event.getId(), "event ID"),
                PaymentProvider.STRIPE,
                eventType.get(),
                getRequiredValue(paymentIntent.getId(), "PaymentIntent ID"),
                getEventTime(event)
        ));
    }

    private Event verifyAndConstructEvent(String payload, String signature) {
        if (payload == null || payload.isBlank() || signature == null || signature.isBlank()) {
            throw new InvalidPaymentWebhookException("Invalid payment webhook");
        }

        try {
            return Webhook.constructEvent(payload, signature, stripeProperties.webhookSecret());
        } catch (SignatureVerificationException | JsonSyntaxException |
                 NumberFormatException | IndexOutOfBoundsException exception) {
            throw new InvalidPaymentWebhookException("Invalid payment webhook", exception);
        }
    }

    private Optional<PaymentWebhookEventType> mapEventType(String stripeEventType) {
        return switch (stripeEventType) {
            case "payment_intent.processing" -> Optional.of(PaymentWebhookEventType.PROCESSING);

            case "payment_intent.succeeded" -> Optional.of(PaymentWebhookEventType.SUCCEEDED);

            case "payment_intent.payment_failed" -> Optional.of(PaymentWebhookEventType.PAYMENT_FAILED);

            case "payment_intent.canceled" -> Optional.of(PaymentWebhookEventType.CANCELLED);

            default -> Optional.empty();
        };
    }

    private PaymentIntent extractPaymentIntent(Event event) {
        StripeObject eventObject = event
                .getDataObjectDeserializer()
                .getObject()
                .orElseThrow(() -> new PaymentProviderException("Payment webhook data could not be deserialized"));

        if (!(eventObject instanceof PaymentIntent paymentIntent)) {
            throw new PaymentProviderException("Payment webhook does not contain a PaymentIntent");
        }

        return paymentIntent;
    }

    private String getRequiredValue(String value, String fieldName) {
        if (value != null && !value.isBlank()) {
            return value;
        }

        throw new PaymentProviderException("Payment webhook is missing " + fieldName);
    }

    private Instant getEventTime(Event event) {
        if (event.getCreated() == null) {
            throw new PaymentProviderException("Payment webhook is missing event creation time");
        }

        return Instant.ofEpochSecond(event.getCreated());
    }
}