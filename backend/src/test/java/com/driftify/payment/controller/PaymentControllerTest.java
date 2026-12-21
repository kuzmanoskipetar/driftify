package com.driftify.payment.controller;

import com.driftify.auth.security.filter.JwtFilter;
import com.driftify.exception.InvalidOperationException;
import com.driftify.payment.exception.PaymentProviderException;
import com.driftify.exception.ResourceNotFoundException;
import com.driftify.exception.UnauthorizedOperationException;
import com.driftify.user.model.User;
import com.driftify.payment.dto.PaymentIntentResponseDTO;
import com.driftify.payment.dto.PaymentStatusResponseDTO;
import com.driftify.payment.model.enumeration.PaymentCurrency;
import com.driftify.payment.model.enumeration.PaymentState;
import com.driftify.payment.service.PaymentInitiationService;
import com.driftify.payment.service.PaymentQueryService;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.ComponentScan;
import org.springframework.context.annotation.FilterType;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@WebMvcTest(
        controllers = PaymentController.class,
        excludeFilters = @ComponentScan.Filter(
                type = FilterType.ASSIGNABLE_TYPE,
                classes = JwtFilter.class
        )
)
@AutoConfigureMockMvc(addFilters = false)
class PaymentControllerTest {

    private static final Long PAYMENT_ID = 50L;
    private static final Long RENTAL_ID = 100L;
    private static final Long RENTER_ID = 200L;
    private static final LocalDateTime PAYMENT_DUE_AT = LocalDateTime.of(2026, 11, 4, 12, 0);
    private static final String CLIENT_SECRET = "pi_driftify_123_secret_test";

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private PaymentInitiationService paymentInitiationService;

    @MockitoBean
    private PaymentQueryService paymentQueryService;

    @BeforeEach
    void setUpAuthentication() {
        User authenticatedUser = User.builder()
                .id(RENTER_ID)
                .username("drift_renter")
                .roles(List.of())
                .build();

        UsernamePasswordAuthenticationToken authentication =
                new UsernamePasswordAuthenticationToken(
                        authenticatedUser,
                        null,
                        authenticatedUser.getAuthorities()
                );

        SecurityContextHolder.getContext().setAuthentication(authentication);
    }

    @AfterEach
    void clearAuthentication() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void shouldInitiateRentalPayment() throws Exception {
        PaymentIntentResponseDTO response = createResponse();

        when(paymentInitiationService.initiatePayment(RENTAL_ID, RENTER_ID))
                .thenReturn(response);

        mockMvc.perform(post("/payments/rentals/{rentalId}/intent", RENTAL_ID))
                .andExpect(status().isOk())
                .andExpect(header().string(HttpHeaders.CACHE_CONTROL, "no-store"))
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
                .andExpect(jsonPath("$.paymentId").value(PAYMENT_ID))
                .andExpect(jsonPath("$.rentalId").value(RENTAL_ID))
                .andExpect(jsonPath("$.amount").value(120.00))
                .andExpect(jsonPath("$.currency").value("EUR"))
                .andExpect(jsonPath("$.paymentDueAt").value("2026-11-04T12:00:00"))
                .andExpect(jsonPath("$.clientSecret").value(CLIENT_SECRET));

        verify(paymentInitiationService).initiatePayment(RENTAL_ID, RENTER_ID);
    }

    @Test
    void shouldReturnRentalPaymentStatus() throws Exception {
        PaymentStatusResponseDTO response = createStatusResponse();

        when(paymentQueryService.getPaymentStatus(RENTAL_ID, RENTER_ID))
                .thenReturn(response);

        mockMvc.perform(get("/payments/rentals/{rentalId}", RENTAL_ID))
                .andExpect(status().isOk())
                .andExpect(header().string(HttpHeaders.CACHE_CONTROL, "no-store"))
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
                .andExpect(jsonPath("$.paymentId").value(PAYMENT_ID))
                .andExpect(jsonPath("$.rentalId").value(RENTAL_ID))
                .andExpect(jsonPath("$.status").value("SUCCEEDED"))
                .andExpect(jsonPath("$.amount").value(120.00))
                .andExpect(jsonPath("$.currency").value("EUR"))
                .andExpect(jsonPath("$.paymentDueAt").value("2026-11-04T12:00:00"));

        verify(paymentQueryService).getPaymentStatus(RENTAL_ID, RENTER_ID);
    }

    @Test
    void shouldRejectPaymentStatusRequestByUnrelatedUser() throws Exception {
        when(paymentQueryService.getPaymentStatus(RENTAL_ID, RENTER_ID))
                .thenThrow(new UnauthorizedOperationException("You are not authorized to view this payment"));

        mockMvc.perform(get("/payments/rentals/{rentalId}", RENTAL_ID))
                .andExpect(status().isForbidden())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
                .andExpect(jsonPath("$.businessErrorCode").value(311))
                .andExpect(jsonPath("$.error").value("You are not authorized to view this payment"));
    }

    @Test
    void shouldReturnNotFoundWhenRentalPaymentDoesNotExist() throws Exception {
        when(paymentQueryService.getPaymentStatus(RENTAL_ID, RENTER_ID))
                .thenThrow(new ResourceNotFoundException("Payment not found for rental"));

        mockMvc.perform(get("/payments/rentals/{rentalId}", RENTAL_ID))
                .andExpect(status().isNotFound())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
                .andExpect(jsonPath("$.businessErrorCode").value(327))
                .andExpect(jsonPath("$.error").value("Payment not found for rental"));
    }

    @Test
    void shouldRejectPaymentInitiationByAnotherUser() throws Exception {
        when(paymentInitiationService.initiatePayment(RENTAL_ID, RENTER_ID))
                .thenThrow(new UnauthorizedOperationException("Only the renter can initiate payment"));

        mockMvc.perform(post("/payments/rentals/{rentalId}/intent", RENTAL_ID))
                .andExpect(status().isForbidden())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
                .andExpect(jsonPath("$.businessErrorCode").value(311))
                .andExpect(jsonPath("$.businessErrorDescription").value("You do not have permission to perform this action"))
                .andExpect(jsonPath("$.error").value("Only the renter can initiate payment"));
    }

    @Test
    void shouldRejectPaymentInitiationAfterDeadline() throws Exception {
        when(paymentInitiationService.initiatePayment(RENTAL_ID, RENTER_ID))
                .thenThrow(new InvalidOperationException("Payment deadline has expired"));

        mockMvc.perform(post("/payments/rentals/{rentalId}/intent", RENTAL_ID))
                .andExpect(status().isBadRequest())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
                .andExpect(jsonPath("$.businessErrorCode").value(324))
                .andExpect(jsonPath("$.businessErrorDescription").value("Invalid operation"))
                .andExpect(jsonPath("$.error").value("Payment deadline has expired"));
    }

    @Test
    void shouldReturnNotFoundWhenRentalHasNoPayment() throws Exception {
        when(paymentInitiationService.initiatePayment(RENTAL_ID, RENTER_ID))
                .thenThrow(new ResourceNotFoundException("Payment not found for rental"));

        mockMvc.perform(post("/payments/rentals/{rentalId}/intent", RENTAL_ID))
                .andExpect(status().isNotFound())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
                .andExpect(jsonPath("$.businessErrorCode").value(327))
                .andExpect(jsonPath("$.businessErrorDescription").value("Resource not found"))
                .andExpect(jsonPath("$.error").value("Payment not found for rental"));
    }

    @Test
    void shouldReturnBadGatewayWhenPaymentProviderFails() throws Exception {
        when(paymentInitiationService.initiatePayment(RENTAL_ID, RENTER_ID))
                .thenThrow(new PaymentProviderException("Internal Stripe failure details"));

        mockMvc.perform(post("/payments/rentals/{rentalId}/intent", RENTAL_ID))
                .andExpect(status().isBadGateway())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
                .andExpect(jsonPath("$.businessErrorCode").value(336))
                .andExpect(jsonPath("$.businessErrorDescription").value("Payment provider is temporarily unavailable"))
                .andExpect(jsonPath("$.error").value("Payment provider is temporarily unavailable"));
    }

    private PaymentIntentResponseDTO createResponse() {
        return PaymentIntentResponseDTO.builder()
                .paymentId(PAYMENT_ID)
                .rentalId(RENTAL_ID)
                .amount(new BigDecimal("120.00"))
                .currency(PaymentCurrency.EUR)
                .paymentDueAt(PAYMENT_DUE_AT)
                .clientSecret(CLIENT_SECRET)
                .build();
    }

    private PaymentStatusResponseDTO createStatusResponse() {
        return PaymentStatusResponseDTO.builder()
                .paymentId(PAYMENT_ID)
                .rentalId(RENTAL_ID)
                .status(PaymentState.SUCCEEDED)
                .amount(new BigDecimal("120.00"))
                .currency(PaymentCurrency.EUR)
                .paymentDueAt(PAYMENT_DUE_AT)
                .build();
    }
}
