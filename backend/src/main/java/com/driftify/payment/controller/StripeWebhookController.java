package com.driftify.payment.controller;

import com.driftify.exception.handler.ExceptionResponse;
import com.driftify.payment.service.PaymentWebhookService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/payments/webhooks")
@RequiredArgsConstructor
@Tag(
        name = "Payment Webhooks",
        description = "Callbacks received from external payment providers."
)
public class StripeWebhookController {

    private static final String STRIPE_SIGNATURE_HEADER = "Stripe-Signature";

    private final PaymentWebhookService paymentWebhookService;

    @Operation(
            summary = "Process Stripe webhook",
            description = """
                    Verifies and processes a webhook sent by Stripe. This endpoint uses
                    Stripe's webhook signature instead of Driftify JWT authentication.
                    """
    )
    @ApiResponses({
            @ApiResponse(
                    responseCode = "200",
                    description = "Webhook accepted"
            ),
            @ApiResponse(
                    responseCode = "400",
                    description = "The webhook payload or Stripe signature is invalid",
                    content = @Content(
                            mediaType = "application/json",
                            schema = @Schema(implementation = ExceptionResponse.class)
                    )
            ),
            @ApiResponse(
                    responseCode = "404",
                    description = "No local payment matches the provider payment reference",
                    content = @Content(
                            mediaType = "application/json",
                            schema = @Schema(implementation = ExceptionResponse.class)
                    )
            ),
            @ApiResponse(
                    responseCode = "502",
                    description = "The external payment provider is temporarily unavailable",
                    content = @Content(
                            mediaType = "application/json",
                            schema = @Schema(implementation = ExceptionResponse.class)
                    )
            )
    })
    @PostMapping("/stripe")
    public ResponseEntity<Void> processStripeWebhook(
            @RequestBody(required = false)
            String payload,

            @RequestHeader(
                    value = STRIPE_SIGNATURE_HEADER,
                    required = false
            )
            String signature
    ) {
        paymentWebhookService.processWebhook(payload, signature);

        return ResponseEntity.ok().build();
    }
}