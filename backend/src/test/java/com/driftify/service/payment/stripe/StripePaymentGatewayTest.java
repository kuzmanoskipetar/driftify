package com.driftify.service.payment.stripe;

import com.driftify.exception.PaymentProviderException;
import com.driftify.model.enumeration.PaymentCurrency;
import com.driftify.model.enumeration.PaymentProvider;
import com.driftify.service.payment.CreatedPaymentIntent;
import com.driftify.service.payment.PaymentIntentRequest;
import com.stripe.StripeClient;
import com.stripe.exception.StripeException;
import com.stripe.model.PaymentIntent;
import com.stripe.net.RequestOptions;
import com.stripe.param.PaymentIntentCreateParams;
import com.stripe.service.PaymentIntentService;
import com.stripe.service.V1Services;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class StripePaymentGatewayTest {

    private static final Long PAYMENT_ID = 42L;
    private static final Long RENTAL_ID = 100L;
    private static final String PROVIDER_PAYMENT_ID = "pi_driftify_test";
    private static final String CLIENT_SECRET = "pi_driftify_test_secret";

    @Mock
    private StripeClient stripeClient;

    @Mock
    private V1Services stripeV1Services;

    @Mock
    private PaymentIntentService paymentIntentService;

    @Mock
    private StripeException stripeException;

    private StripePaymentGateway paymentGateway;

    @BeforeEach
    void setUp() {
        paymentGateway = new StripePaymentGateway(stripeClient);
    }

    @Test
    void shouldCreateStripePaymentIntent() throws StripeException {
        PaymentIntentRequest request = createRequest(new BigDecimal("250.50"));

        PaymentIntent stripePaymentIntent = createStripePaymentIntent(PROVIDER_PAYMENT_ID, CLIENT_SECRET);

        prepareSuccessfulStripeCreation(stripePaymentIntent);

        CreatedPaymentIntent createdPaymentIntent = paymentGateway.createPaymentIntent(request);

        ArgumentCaptor<PaymentIntentCreateParams> parametersCaptor = ArgumentCaptor.forClass(PaymentIntentCreateParams.class);

        ArgumentCaptor<RequestOptions> requestOptionsCaptor = ArgumentCaptor.forClass(RequestOptions.class);

        verify(paymentIntentService).create(
                parametersCaptor.capture(),
                requestOptionsCaptor.capture()
        );

        PaymentIntentCreateParams capturedParameters = parametersCaptor.getValue();
        RequestOptions capturedRequestOptions = requestOptionsCaptor.getValue();

        assertAll(
                () -> assertEquals(
                        PaymentProvider.STRIPE,
                        createdPaymentIntent.provider()
                ),
                () -> assertEquals(
                        PROVIDER_PAYMENT_ID,
                        createdPaymentIntent.providerPaymentId()
                ),
                () -> assertEquals(
                        CLIENT_SECRET,
                        createdPaymentIntent.clientSecret()
                ),
                () -> assertEquals(
                        25050L,
                        capturedParameters.getAmount()
                ),
                () -> assertEquals(
                        "eur",
                        capturedParameters.getCurrency()
                ),
                () -> assertEquals(
                        "Driftify rental 100",
                        capturedParameters.getDescription()
                ),
                () -> assertEquals(
                        PAYMENT_ID.toString(),
                        capturedParameters.getMetadata().get("driftify_payment_id")
                ),
                () -> assertEquals(
                        RENTAL_ID.toString(),
                        capturedParameters.getMetadata().get("driftify_rental_id")
                ),
                () -> assertTrue(capturedParameters.getAutomaticPaymentMethods().getEnabled()),
                () -> assertEquals(
                        "driftify-payment-intent-42",
                        capturedRequestOptions.getIdempotencyKey()
                )
        );
    }

    @Test
    void shouldTranslateStripeException() throws StripeException {
        PaymentIntentRequest request = createRequest(new BigDecimal("250.00"));

        prepareStripeClient();

        when(paymentIntentService.create(
                any(PaymentIntentCreateParams.class),
                any(RequestOptions.class)
        )).thenThrow(stripeException);

        PaymentProviderException exception = assertThrows(
                PaymentProviderException.class,
                () -> paymentGateway.createPaymentIntent(request)
        );

        assertAll(
                () -> assertEquals(
                        "Failed to create payment with the payment provider",
                        exception.getMessage()
                ),
                () -> assertSame(stripeException, exception.getCause())
        );
    }

    @Test
    void shouldRetrieveExistingStripePaymentIntent() throws StripeException {
        PaymentIntent stripePaymentIntent = createStripePaymentIntent(PROVIDER_PAYMENT_ID, CLIENT_SECRET);

        prepareStripeClient();

        when(paymentIntentService.retrieve(PROVIDER_PAYMENT_ID))
                .thenReturn(stripePaymentIntent);

        CreatedPaymentIntent retrievedPaymentIntent = paymentGateway.retrievePaymentIntent(PROVIDER_PAYMENT_ID);

        assertAll(
                () -> assertEquals(
                        PaymentProvider.STRIPE,
                        retrievedPaymentIntent.provider()
                ),
                () -> assertEquals(
                        PROVIDER_PAYMENT_ID,
                        retrievedPaymentIntent.providerPaymentId()
                ),
                () -> assertEquals(
                        CLIENT_SECRET,
                        retrievedPaymentIntent.clientSecret()
                )
        );

        verify(paymentIntentService).retrieve(PROVIDER_PAYMENT_ID);
        verify(paymentIntentService, never()).create(any(PaymentIntentCreateParams.class), any(RequestOptions.class));
    }

    @Test
    void shouldTranslateStripeExceptionDuringPaymentIntentRetrieval() throws StripeException {
        prepareStripeClient();

        when(paymentIntentService.retrieve(PROVIDER_PAYMENT_ID))
                .thenThrow(stripeException);

        PaymentProviderException exception = assertThrows(
                PaymentProviderException.class,
                () -> paymentGateway.retrievePaymentIntent(PROVIDER_PAYMENT_ID)
        );

        assertAll(
                () -> assertEquals(
                        "Failed to retrieve payment from the payment provider",
                        exception.getMessage()
                ),
                () -> assertSame(stripeException, exception.getCause())
        );
    }

    @Test
    void shouldRejectProviderResponseWithoutPaymentIntentId() throws StripeException {
        PaymentIntent stripePaymentIntent = createStripePaymentIntent(null, CLIENT_SECRET);

        prepareSuccessfulStripeCreation(stripePaymentIntent);

        PaymentProviderException exception = assertThrows(
                PaymentProviderException.class,
                () -> paymentGateway.createPaymentIntent(createRequest(new BigDecimal("250.00")))
        );

        assertEquals(
                "Payment provider response is missing payment intent ID",
                exception.getMessage()
        );
    }

    @Test
    void shouldRejectProviderResponseWithoutClientSecret() throws StripeException {
        PaymentIntent stripePaymentIntent = createStripePaymentIntent(PROVIDER_PAYMENT_ID, null);

        prepareSuccessfulStripeCreation(stripePaymentIntent);

        PaymentProviderException exception = assertThrows(
                PaymentProviderException.class,
                () -> paymentGateway.createPaymentIntent(createRequest(new BigDecimal("250.00")))
        );

        assertEquals(
                "Payment provider response is missing client secret",
                exception.getMessage()
        );
    }

    @ParameterizedTest
    @ValueSource(strings = {"10.001", "92233720368547758.08"})
    void shouldRejectAmountThatCannotBeRepresentedInMinorUnits(String amount) {
        PaymentIntentRequest request = createRequest(new BigDecimal(amount));

        PaymentProviderException exception = assertThrows(
                PaymentProviderException.class,
                () -> paymentGateway.createPaymentIntent(request)
        );

        assertEquals(
                "Payment amount cannot be represented in the currency's minor unit",
                exception.getMessage()
        );

        verifyNoInteractions(stripeClient);
    }

    private void prepareStripeClient() {
        when(stripeClient.v1())
                .thenReturn(stripeV1Services);

        when(stripeV1Services.paymentIntents())
                .thenReturn(paymentIntentService);
    }

    private void prepareSuccessfulStripeCreation(PaymentIntent stripePaymentIntent) throws StripeException {
        prepareStripeClient();

        when(paymentIntentService.create(
                any(PaymentIntentCreateParams.class),
                any(RequestOptions.class)
        )).thenReturn(stripePaymentIntent);
    }

    private PaymentIntentRequest createRequest(BigDecimal amount) {
        return new PaymentIntentRequest(
                PAYMENT_ID,
                RENTAL_ID,
                amount,
                PaymentCurrency.EUR
        );
    }

    private PaymentIntent createStripePaymentIntent(String providerPaymentId, String clientSecret) {
        PaymentIntent paymentIntent = new PaymentIntent();
        paymentIntent.setId(providerPaymentId);
        paymentIntent.setClientSecret(clientSecret);

        return paymentIntent;
    }
}
