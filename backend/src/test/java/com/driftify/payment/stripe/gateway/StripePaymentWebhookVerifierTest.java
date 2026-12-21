package com.driftify.payment.stripe.gateway;

import com.driftify.payment.stripe.config.StripeProperties;
import com.driftify.payment.exception.InvalidPaymentWebhookException;
import com.driftify.payment.exception.PaymentProviderException;
import com.driftify.payment.model.enumeration.PaymentProvider;
import com.driftify.payment.gateway.PaymentWebhookEvent;
import com.driftify.payment.gateway.PaymentWebhookEventType;
import com.google.gson.JsonObject;
import com.google.gson.JsonSyntaxException;
import com.stripe.Stripe;
import com.stripe.exception.SignatureVerificationException;
import com.stripe.net.Webhook;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;

import java.security.GeneralSecurityException;
import java.time.Instant;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;

class StripePaymentWebhookVerifierTest {

    private static final String WEBHOOK_SECRET = "whsec_driftify_test";
    private static final String EVENT_ID = "evt_driftify_test";
    private static final String PROVIDER_PAYMENT_ID = "pi_driftify_test";
    private static final long EVENT_CREATED_AT = 1793491200L;

    private StripePaymentWebhookVerifier webhookVerifier;

    @BeforeEach
    void setUp() {
        StripeProperties stripeProperties = new StripeProperties("sk_test_driftify", WEBHOOK_SECRET);

        webhookVerifier = new StripePaymentWebhookVerifier(stripeProperties);
    }

    @ParameterizedTest
    @CsvSource({
            "payment_intent.processing, PROCESSING",
            "payment_intent.succeeded, SUCCEEDED",
            "payment_intent.payment_failed, PAYMENT_FAILED",
            "payment_intent.canceled, CANCELLED"
    })
    void shouldTranslateSupportedEvent(String stripeEventType, PaymentWebhookEventType expectedType) throws GeneralSecurityException {
        String payload = createEventPayload(stripeEventType).toString();
        String signature = signPayload(payload);

        PaymentWebhookEvent event = webhookVerifier.verifyAndParse(payload, signature).orElseThrow();

        assertAll(
                () -> assertEquals(EVENT_ID, event.eventId()),
                () -> assertEquals(PaymentProvider.STRIPE, event.provider()),
                () -> assertEquals(expectedType, event.type()),
                () -> assertEquals(PROVIDER_PAYMENT_ID, event.providerPaymentId()),
                () -> assertEquals(Instant.ofEpochSecond(EVENT_CREATED_AT), event.occurredAt())
        );
    }

    @Test
    void shouldIgnoreVerifiedUnsupportedEvent() throws GeneralSecurityException {
        String payload = createEventPayload("payment_intent.created").toString();
        String signature = signPayload(payload);

        Optional<PaymentWebhookEvent> event = webhookVerifier.verifyAndParse(payload, signature);

        assertTrue(event.isEmpty());
    }

    @ParameterizedTest
    @ValueSource(strings = {"payment_intent.succeeded", "payment_intent.created"})
    void shouldRejectIncorrectSignatureEvenForUnsupportedEvent(String eventType) throws GeneralSecurityException {
        String payload = createEventPayload(eventType).toString();
        String signature = Webhook.Signature.generateSignatureHeader(payload, "whsec_wrong_secret");

        InvalidPaymentWebhookException exception = assertThrows(
                InvalidPaymentWebhookException.class,
                () -> webhookVerifier.verifyAndParse(payload, signature)
        );

        assertAll(
                () -> assertEquals("Invalid payment webhook", exception.getMessage()),
                () -> assertInstanceOf(SignatureVerificationException.class, exception.getCause())
        );
    }

    @Test
    void shouldRejectPayloadModifiedAfterSigning() throws GeneralSecurityException {
        String originalPayload = createEventPayload("payment_intent.succeeded").toString();
        String signature = signPayload(originalPayload);

        String modifiedPayload = originalPayload.replace(PROVIDER_PAYMENT_ID, "pi_another_payment");

        InvalidPaymentWebhookException exception = assertThrows(
                InvalidPaymentWebhookException.class,
                () -> webhookVerifier.verifyAndParse(modifiedPayload, signature)
        );

        assertInstanceOf(SignatureVerificationException.class, exception.getCause());
    }

    @Test
    void shouldRejectExpiredSignature() throws GeneralSecurityException {
        String payload = createEventPayload("payment_intent.succeeded").toString();
        long expiredTimestamp = Instant.now().minusSeconds(3600).getEpochSecond();

        String signature = Webhook.Signature.generateSignatureHeader(payload, WEBHOOK_SECRET, expiredTimestamp);

        InvalidPaymentWebhookException exception = assertThrows(
                InvalidPaymentWebhookException.class,
                () -> webhookVerifier.verifyAndParse(payload, signature)
        );

        assertInstanceOf(SignatureVerificationException.class, exception.getCause());
    }

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {" ", "\t", "\n"})
    void shouldRejectMissingOrBlankPayload(String payload) {
        InvalidPaymentWebhookException exception = assertThrows(
                InvalidPaymentWebhookException.class,
                () -> webhookVerifier.verifyAndParse(payload, "t=123,v1=signature")
        );

        assertAll(
                () -> assertEquals("Invalid payment webhook", exception.getMessage()),
                () -> assertNull(exception.getCause())
        );
    }

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {" ", "\t", "\n"})
    void shouldRejectMissingOrBlankSignature(String signature) {
        String payload = createEventPayload("payment_intent.succeeded").toString();

        InvalidPaymentWebhookException exception = assertThrows(
                InvalidPaymentWebhookException.class,
                () -> webhookVerifier.verifyAndParse(payload, signature)
        );

        assertAll(
                () -> assertEquals("Invalid payment webhook", exception.getMessage()),
                () -> assertNull(exception.getCause())
        );
    }

    @ParameterizedTest
    @ValueSource(strings = {"t=not-a-number,v1=abc", "t", "t=123,v1"})
    void shouldRejectMalformedSignatureHeader(String signature) {
        String payload = createEventPayload("payment_intent.succeeded").toString();

        InvalidPaymentWebhookException exception = assertThrows(
                InvalidPaymentWebhookException.class,
                () -> webhookVerifier.verifyAndParse(payload, signature)
        );

        assertAll(
                () -> assertEquals("Invalid payment webhook", exception.getMessage()),
                () -> assertNotNull(exception.getCause())
        );
    }

    @Test
    void shouldRejectSignedMalformedJson() throws GeneralSecurityException {
        String payload = "{\"id\":";
        String signature = signPayload(payload);

        InvalidPaymentWebhookException exception = assertThrows(
                InvalidPaymentWebhookException.class,
                () -> webhookVerifier.verifyAndParse(payload, signature)
        );

        assertInstanceOf(JsonSyntaxException.class, exception.getCause());
    }

    @Test
    void shouldRejectEventWithIncompatibleApiVersion() throws GeneralSecurityException {
        JsonObject eventPayload = createEventPayload("payment_intent.succeeded");
        eventPayload.addProperty("api_version", "2017-01-27");

        String payload = eventPayload.toString();
        String signature = signPayload(payload);

        PaymentProviderException exception = assertThrows(
                PaymentProviderException.class,
                () -> webhookVerifier.verifyAndParse(payload, signature)
        );

        assertEquals("Payment webhook data could not be deserialized", exception.getMessage());
    }

    @Test
    void shouldRejectSupportedEventContainingDifferentResourceType() throws GeneralSecurityException {
        JsonObject eventPayload = createEventPayload("payment_intent.succeeded");
        JsonObject resource = eventPayload.getAsJsonObject("data").getAsJsonObject("object");
        resource.addProperty("object", "customer");
        resource.addProperty("id", "cus_driftify_test");

        String payload = eventPayload.toString();
        String signature = signPayload(payload);

        PaymentProviderException exception = assertThrows(
                PaymentProviderException.class,
                () -> webhookVerifier.verifyAndParse(payload, signature)
        );

        assertEquals("Payment webhook does not contain a PaymentIntent", exception.getMessage());
    }

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {" "})
    void shouldRejectMissingOrBlankEventId(String eventId) throws GeneralSecurityException {
        JsonObject eventPayload = createEventPayload("payment_intent.succeeded");
        eventPayload.addProperty("id", eventId);

        String payload = eventPayload.toString();
        String signature = signPayload(payload);

        PaymentProviderException exception = assertThrows(
                PaymentProviderException.class,
                () -> webhookVerifier.verifyAndParse(payload, signature)
        );

        assertEquals("Payment webhook is missing event ID", exception.getMessage());
    }

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {" "})
    void shouldRejectMissingOrBlankPaymentIntentId(String paymentIntentId) throws GeneralSecurityException {
        JsonObject eventPayload = createEventPayload("payment_intent.succeeded");
        eventPayload.getAsJsonObject("data").getAsJsonObject("object").addProperty("id", paymentIntentId);

        String payload = eventPayload.toString();
        String signature = signPayload(payload);

        PaymentProviderException exception = assertThrows(
                PaymentProviderException.class,
                () -> webhookVerifier.verifyAndParse(payload, signature)
        );

        assertEquals("Payment webhook is missing PaymentIntent ID", exception.getMessage());
    }

    @Test
    void shouldRejectMissingEventCreationTime() throws GeneralSecurityException {
        JsonObject eventPayload = createEventPayload("payment_intent.succeeded");
        eventPayload.remove("created");

        String payload = eventPayload.toString();
        String signature = signPayload(payload);

        PaymentProviderException exception = assertThrows(
                PaymentProviderException.class,
                () -> webhookVerifier.verifyAndParse(payload, signature)
        );

        assertEquals("Payment webhook is missing event creation time", exception.getMessage());
    }

    private JsonObject createEventPayload(String eventType) {
        JsonObject paymentIntent = new JsonObject();
        paymentIntent.addProperty("id", PROVIDER_PAYMENT_ID);
        paymentIntent.addProperty("object", "payment_intent");

        JsonObject data = new JsonObject();
        data.add("object", paymentIntent);

        JsonObject event = new JsonObject();
        event.addProperty("id", EVENT_ID);
        event.addProperty("object", "event");
        event.addProperty("api_version", Stripe.API_VERSION);
        event.addProperty("type", eventType);
        event.addProperty("created", EVENT_CREATED_AT);
        event.add("data", data);

        return event;
    }

    private String signPayload(String payload) throws GeneralSecurityException {
        return Webhook.Signature.generateSignatureHeader(payload, WEBHOOK_SECRET);
    }
}
