package com.driftify.payment.controller;

import com.driftify.auth.security.filter.JwtFilter;
import com.driftify.payment.exception.InvalidPaymentWebhookException;
import com.driftify.payment.exception.PaymentProviderException;
import com.driftify.payment.service.PaymentWebhookService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.ComponentScan;
import org.springframework.context.annotation.FilterType;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.verify;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@WebMvcTest(
        controllers = StripeWebhookController.class,
        excludeFilters = @ComponentScan.Filter(
                type = FilterType.ASSIGNABLE_TYPE,
                classes = JwtFilter.class
        )
)
@AutoConfigureMockMvc(addFilters = false)
class StripeWebhookControllerTest {

    private static final String WEBHOOK_PATH = "/payments/webhooks/stripe";
    private static final String PAYLOAD = "{\"type\":\"payment_intent.succeeded\"}";
    private static final String SIGNATURE = "t=1762500000,v1=valid-signature";

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private PaymentWebhookService paymentWebhookService;

    @Test
    void shouldProcessStripeWebhook() throws Exception {
        mockMvc.perform(post(WEBHOOK_PATH)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(PAYLOAD)
                        .header("Stripe-Signature", SIGNATURE))
                .andExpect(status().isOk())
                .andExpect(content().string(""));

        verify(paymentWebhookService).processWebhook(PAYLOAD, SIGNATURE);
    }

    @Test
    void shouldReturnBadRequestWhenStripeWebhookIsInvalid() throws Exception {
        doThrow(new InvalidPaymentWebhookException("Internal signature validation details"))
                .when(paymentWebhookService)
                .processWebhook(PAYLOAD, SIGNATURE);

        mockMvc.perform(post(WEBHOOK_PATH)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(PAYLOAD)
                        .header("Stripe-Signature", SIGNATURE))
                .andExpect(status().isBadRequest())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
                .andExpect(jsonPath("$.businessErrorCode").value(337))
                .andExpect(jsonPath("$.businessErrorDescription").value("Invalid payment webhook"))
                .andExpect(jsonPath("$.error").value("Invalid payment webhook"));
    }

    @Test
    void shouldReturnBadGatewayWhenPaymentProviderFails() throws Exception {
        doThrow(new PaymentProviderException("Internal Stripe failure details"))
                .when(paymentWebhookService)
                .processWebhook(PAYLOAD, SIGNATURE);

        mockMvc.perform(post(WEBHOOK_PATH)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(PAYLOAD)
                        .header("Stripe-Signature", SIGNATURE))
                .andExpect(status().isBadGateway())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
                .andExpect(jsonPath("$.businessErrorCode").value(336))
                .andExpect(jsonPath("$.businessErrorDescription").value("Payment provider is temporarily unavailable"))
                .andExpect(jsonPath("$.error").value("Payment provider is temporarily unavailable"));
    }

    @Test
    void shouldReturnBadRequestWhenStripeSignatureIsMissing() throws Exception {
        doThrow(new InvalidPaymentWebhookException("Invalid payment webhook"))
                .when(paymentWebhookService)
                .processWebhook(PAYLOAD, null);

        mockMvc.perform(post(WEBHOOK_PATH)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(PAYLOAD))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.businessErrorCode").value(337))
                .andExpect(jsonPath("$.error").value("Invalid payment webhook"));

        verify(paymentWebhookService).processWebhook(PAYLOAD, null);
    }

    @Test
    void shouldReturnBadRequestWhenStripePayloadIsMissing() throws Exception {
        doThrow(new InvalidPaymentWebhookException("Invalid payment webhook"))
                .when(paymentWebhookService)
                .processWebhook(null, SIGNATURE);

        mockMvc.perform(post(WEBHOOK_PATH)
                        .header("Stripe-Signature", SIGNATURE))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.businessErrorCode").value(337))
                .andExpect(jsonPath("$.error").value("Invalid payment webhook"));

        verify(paymentWebhookService).processWebhook(null, SIGNATURE);
    }
}
