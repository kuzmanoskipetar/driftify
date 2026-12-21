package com.driftify.payment.stripe.gateway;

import com.driftify.payment.exception.PaymentProviderException;
import com.driftify.payment.model.enumeration.PaymentCurrency;
import com.driftify.payment.model.enumeration.PaymentProvider;
import com.driftify.payment.gateway.PaymentRefundRequest;
import com.driftify.payment.gateway.ProviderRefundSnapshot;
import com.driftify.payment.gateway.ProviderRefundStatus;
import com.stripe.StripeClient;
import com.stripe.exception.StripeException;
import com.stripe.model.Refund;
import com.stripe.net.RequestOptions;
import com.stripe.param.RefundCreateParams;
import com.stripe.service.RefundService;
import com.stripe.service.V1Services;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class StripePaymentRefundGatewayTest {

    private static final Long PAYMENT_ID = 42L;
    private static final Long REFUND_ID = 75L;
    private static final String PROVIDER_PAYMENT_ID = "pi_driftify_test";
    private static final String PROVIDER_REFUND_ID = "re_driftify_test";

    @Mock
    private StripeClient stripeClient;

    @Mock
    private V1Services stripeV1Services;

    @Mock
    private RefundService refundService;

    @Mock
    private StripeException stripeException;

    private StripePaymentGateway paymentGateway;

    @BeforeEach
    void setUp() {
        paymentGateway = new StripePaymentGateway(stripeClient);
    }

    @Test
    void shouldCreateStripeRefund() throws StripeException {
        PaymentRefundRequest request = createRequest(new BigDecimal("120.00"));
        Refund stripeRefund = createStripeRefund("succeeded");

        prepareStripeClient();

        when(refundService.create(
                any(RefundCreateParams.class),
                any(RequestOptions.class)
        )).thenReturn(stripeRefund);

        ProviderRefundSnapshot snapshot = paymentGateway.createRefund(request);

        ArgumentCaptor<RefundCreateParams> parametersCaptor = ArgumentCaptor.forClass(RefundCreateParams.class);
        ArgumentCaptor<RequestOptions> requestOptionsCaptor = ArgumentCaptor.forClass(RequestOptions.class);

        verify(refundService).create(
                parametersCaptor.capture(),
                requestOptionsCaptor.capture()
        );

        RefundCreateParams parameters = parametersCaptor.getValue();
        RequestOptions requestOptions = requestOptionsCaptor.getValue();
        Map<?, ?> metadata = (Map<?, ?>) parameters.getMetadata();

        assertAll(
                () -> assertEquals(PROVIDER_PAYMENT_ID, parameters.getPaymentIntent()),
                () -> assertEquals(12000L, parameters.getAmount()),
                () -> assertEquals(REFUND_ID.toString(), metadata.get("driftify_refund_id")),
                () -> assertEquals(PAYMENT_ID.toString(), metadata.get("driftify_payment_id")),
                () -> assertEquals("driftify-payment-refund-75", requestOptions.getIdempotencyKey()),
                () -> assertEquals(PaymentProvider.STRIPE, snapshot.provider()),
                () -> assertEquals(PROVIDER_REFUND_ID, snapshot.providerRefundId()),
                () -> assertEquals(PROVIDER_PAYMENT_ID, snapshot.providerPaymentId()),
                () -> assertEquals(ProviderRefundStatus.SUCCEEDED, snapshot.status()),
                () -> assertEquals(12000L, snapshot.amountInMinorUnits()),
                () -> assertEquals("eur", snapshot.currency())
        );
    }

    @ParameterizedTest
    @CsvSource({
            "pending, PENDING",
            "requires_action, REQUIRES_ACTION",
            "succeeded, SUCCEEDED",
            "failed, FAILED",
            "canceled, CANCELLED"
    })
    void shouldRetrieveStripeRefundSnapshot(
            String stripeStatus,
            ProviderRefundStatus expectedStatus
    ) throws StripeException {
        Refund stripeRefund = createStripeRefund(stripeStatus);

        prepareStripeClient();

        when(refundService.retrieve(PROVIDER_REFUND_ID))
                .thenReturn(stripeRefund);

        ProviderRefundSnapshot snapshot = paymentGateway.retrieveRefundSnapshot(PROVIDER_REFUND_ID);

        assertAll(
                () -> assertEquals(PaymentProvider.STRIPE, snapshot.provider()),
                () -> assertEquals(PROVIDER_REFUND_ID, snapshot.providerRefundId()),
                () -> assertEquals(PROVIDER_PAYMENT_ID, snapshot.providerPaymentId()),
                () -> assertEquals(expectedStatus, snapshot.status()),
                () -> assertEquals(12000L, snapshot.amountInMinorUnits()),
                () -> assertEquals("eur", snapshot.currency())
        );

        verify(refundService).retrieve(PROVIDER_REFUND_ID);
    }

    @Test
    void shouldTranslateStripeExceptionDuringRefundCreation() throws StripeException {
        prepareStripeClient();

        when(refundService.create(
                any(RefundCreateParams.class),
                any(RequestOptions.class)
        )).thenThrow(stripeException);

        PaymentProviderException exception = assertThrows(
                PaymentProviderException.class,
                () -> paymentGateway.createRefund(createRequest(new BigDecimal("120.00")))
        );

        assertAll(
                () -> assertEquals("Failed to create refund with the payment provider", exception.getMessage()),
                () -> assertSame(stripeException, exception.getCause())
        );
    }

    @Test
    void shouldTranslateStripeExceptionDuringRefundRetrieval() throws StripeException {
        prepareStripeClient();

        when(refundService.retrieve(PROVIDER_REFUND_ID))
                .thenThrow(stripeException);

        PaymentProviderException exception = assertThrows(
                PaymentProviderException.class,
                () -> paymentGateway.retrieveRefundSnapshot(PROVIDER_REFUND_ID)
        );

        assertAll(
                () -> assertEquals("Failed to retrieve refund from the payment provider", exception.getMessage()),
                () -> assertSame(stripeException, exception.getCause())
        );
    }

    @Test
    void shouldRejectRefundForUnexpectedPayment() throws StripeException {
        Refund stripeRefund = createStripeRefund("succeeded");
        stripeRefund.setPaymentIntent("pi_unexpected");

        prepareSuccessfulRefundCreation(stripeRefund);

        PaymentProviderException exception = assertThrows(
                PaymentProviderException.class,
                () -> paymentGateway.createRefund(createRequest(new BigDecimal("120.00")))
        );

        assertEquals(
                "Payment provider returned a refund for an unexpected payment",
                exception.getMessage()
        );
    }

    @Test
    void shouldRejectUnexpectedRefundAmount() throws StripeException {
        Refund stripeRefund = createStripeRefund("succeeded");
        stripeRefund.setAmount(10000L);

        prepareSuccessfulRefundCreation(stripeRefund);

        PaymentProviderException exception = assertThrows(
                PaymentProviderException.class,
                () -> paymentGateway.createRefund(createRequest(new BigDecimal("120.00")))
        );

        assertEquals(
                "Payment provider returned an unexpected refund amount",
                exception.getMessage()
        );
    }

    @Test
    void shouldRejectUnexpectedRefundCurrency() throws StripeException {
        Refund stripeRefund = createStripeRefund("succeeded");
        stripeRefund.setCurrency("usd");

        prepareSuccessfulRefundCreation(stripeRefund);

        PaymentProviderException exception = assertThrows(
                PaymentProviderException.class,
                () -> paymentGateway.createRefund(createRequest(new BigDecimal("120.00")))
        );

        assertEquals(
                "Payment provider returned an unexpected refund currency",
                exception.getMessage()
        );
    }

    @Test
    void shouldRejectUnexpectedRefundDuringRetrieval() throws StripeException {
        Refund stripeRefund = createStripeRefund("succeeded");
        stripeRefund.setId("re_unexpected");

        prepareStripeClient();

        when(refundService.retrieve(PROVIDER_REFUND_ID))
                .thenReturn(stripeRefund);

        PaymentProviderException exception = assertThrows(
                PaymentProviderException.class,
                () -> paymentGateway.retrieveRefundSnapshot(PROVIDER_REFUND_ID)
        );

        assertEquals(
                "Payment provider returned an unexpected refund",
                exception.getMessage()
        );
    }

    @Test
    void shouldRejectUnsupportedRefundStatus() throws StripeException {
        Refund stripeRefund = createStripeRefund("unknown_status");

        prepareStripeClient();

        when(refundService.retrieve(PROVIDER_REFUND_ID))
                .thenReturn(stripeRefund);

        PaymentProviderException exception = assertThrows(
                PaymentProviderException.class,
                () -> paymentGateway.retrieveRefundSnapshot(PROVIDER_REFUND_ID)
        );

        assertEquals(
                "Payment provider returned an unsupported refund status",
                exception.getMessage()
        );
    }

    @ParameterizedTest
    @ValueSource(strings = {"10.001", "92233720368547758.08"})
    void shouldRejectRefundAmountThatCannotBeRepresentedInMinorUnits(String amount) {
        PaymentProviderException exception = assertThrows(
                PaymentProviderException.class,
                () -> paymentGateway.createRefund(createRequest(new BigDecimal(amount)))
        );

        assertEquals(
                "Refund amount cannot be represented in the currency's minor unit",
                exception.getMessage()
        );

        verifyNoInteractions(stripeClient);
    }

    private void prepareStripeClient() {
        when(stripeClient.v1())
                .thenReturn(stripeV1Services);

        when(stripeV1Services.refunds())
                .thenReturn(refundService);
    }

    private void prepareSuccessfulRefundCreation(Refund stripeRefund) throws StripeException {
        prepareStripeClient();

        when(refundService.create(
                any(RefundCreateParams.class),
                any(RequestOptions.class)
        )).thenReturn(stripeRefund);
    }

    private PaymentRefundRequest createRequest(BigDecimal amount) {
        return new PaymentRefundRequest(
                REFUND_ID,
                PAYMENT_ID,
                PROVIDER_PAYMENT_ID,
                amount,
                PaymentCurrency.EUR
        );
    }

    private Refund createStripeRefund(String status) {
        Refund refund = new Refund();
        refund.setId(PROVIDER_REFUND_ID);
        refund.setPaymentIntent(PROVIDER_PAYMENT_ID);
        refund.setStatus(status);
        refund.setAmount(12000L);
        refund.setCurrency("EUR");

        return refund;
    }
}
