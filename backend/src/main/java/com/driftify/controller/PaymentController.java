package com.driftify.controller;

import com.driftify.exception.handler.ExceptionResponse;
import com.driftify.model.User;
import com.driftify.model.dto.PaymentIntentResponseDTO;
import com.driftify.service.PaymentInitiationService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.http.CacheControl;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import static com.driftify.config.OpenApiConfig.BEARER_AUTH_SCHEME;

@RestController
@RequestMapping("/payments")
@RequiredArgsConstructor
@Tag(
        name = "Payments",
        description = "Payment initiation and processing operations."
)
@SecurityRequirement(name = BEARER_AUTH_SCHEME)
public class PaymentController {

    private final PaymentInitiationService paymentInitiationService;

    @Operation(
            summary = "Initiate rental payment",
            description = """
                    Creates or retrieves the payment provider's PaymentIntent for an approved
                    rental. Only the rental's renter may initiate payment. Repeated requests
                    reuse the existing PaymentIntent.
                    """
    )
    @ApiResponses({
            @ApiResponse(
                    responseCode = "200",
                    description = "PaymentIntent prepared successfully",
                    content = @Content(
                            mediaType = "application/json",
                            schema = @Schema(implementation = PaymentIntentResponseDTO.class)
                    )
            ),
            @ApiResponse(
                    responseCode = "400",
                    description = "The rental or payment state is invalid, or the payment deadline has expired",
                    content = @Content(
                            mediaType = "application/json",
                            schema = @Schema(implementation = ExceptionResponse.class)
                    )
            ),
            @ApiResponse(
                    responseCode = "401",
                    description = "Authentication is required",
                    content = @Content(
                            mediaType = "application/json",
                            schema = @Schema(implementation = ExceptionResponse.class)
                    )
            ),
            @ApiResponse(
                    responseCode = "403",
                    description = "Only the rental's renter may initiate payment",
                    content = @Content(
                            mediaType = "application/json",
                            schema = @Schema(implementation = ExceptionResponse.class)
                    )
            ),
            @ApiResponse(
                    responseCode = "404",
                    description = "Payment was not found for the rental",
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
    @PostMapping("/rentals/{rentalId}/intent")
    public ResponseEntity<PaymentIntentResponseDTO> initiatePayment(
            @Parameter(
                    description = "Identifier of the approved rental",
                    example = "100"
            )
            @PathVariable
            Long rentalId,

            @AuthenticationPrincipal
            User user
    ) {
        PaymentIntentResponseDTO response = paymentInitiationService.initiatePayment(rentalId, user.getId());

        return ResponseEntity
                .ok()
                .cacheControl(CacheControl.noStore())
                .body(response);
    }
}