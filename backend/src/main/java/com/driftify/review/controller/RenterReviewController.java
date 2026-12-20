package com.driftify.review.controller;

import com.driftify.exception.handler.ExceptionResponse;
import com.driftify.user.model.User;
import com.driftify.review.dto.RenterReviewRequestDTO;
import com.driftify.review.dto.RenterReviewResponseDTO;
import com.driftify.review.service.RenterReviewService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.headers.Header;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;

import java.net.URI;

import static com.driftify.config.OpenApiConfig.BEARER_AUTH_SCHEME;

@RestController
@RequestMapping("/renter-reviews")
@RequiredArgsConstructor
@Validated
@Tag(
        name = "Renter Reviews",
        description = "Owner-to-renter review creation and retrieval operations."
)
@SecurityRequirement(name = BEARER_AUTH_SCHEME)
public class RenterReviewController {

    private final RenterReviewService renterReviewService;

    @Operation(
            summary = "Review a renter",
            description = """
                    Creates one renter review for a completed rental. Only the owner of the
                    rented car may review the renter, and each rental may receive one renter review.
                    """
    )
    @ApiResponses({
            @ApiResponse(
                    responseCode = "201",
                    description = "Renter review created successfully",
                    headers = @Header(
                            name = "Location",
                            description = "URI of the authenticated owner's review for the rental"
                    ),
                    content = @Content(
                            mediaType = "application/json",
                            schema = @Schema(implementation = RenterReviewResponseDTO.class)
                    )
            ),
            @ApiResponse(
                    responseCode = "400",
                    description = "Request validation failed or the rental is not completed",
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
                    description = "The authenticated user does not own the rented car",
                    content = @Content(
                            mediaType = "application/json",
                            schema = @Schema(implementation = ExceptionResponse.class)
                    )
            ),
            @ApiResponse(
                    responseCode = "404",
                    description = "The rental or authenticated user was not found",
                    content = @Content(
                            mediaType = "application/json",
                            schema = @Schema(implementation = ExceptionResponse.class)
                    )
            ),
            @ApiResponse(
                    responseCode = "409",
                    description = "A renter review already exists for this rental",
                    content = @Content(
                            mediaType = "application/json",
                            schema = @Schema(implementation = ExceptionResponse.class)
                    )
            )
    })
    @PostMapping
    public ResponseEntity<RenterReviewResponseDTO> createReview(
            @Valid @RequestBody RenterReviewRequestDTO requestDTO,
            @AuthenticationPrincipal User user
    ) {
        RenterReviewResponseDTO createdReview = renterReviewService.createReview(user.getId(), requestDTO);

        URI createdReviewLocation = ServletUriComponentsBuilder
                .fromCurrentRequest()
                .path("/my-reviews/{rentalId}")
                .buildAndExpand(createdReview.getRentalId())
                .toUri();

        return ResponseEntity
                .created(createdReviewLocation)
                .body(createdReview);
    }

    @Operation(
            summary = "Get reviews received by a renter",
            description = """
                    Returns reviews received by the specified renter, ordered from newest to oldest.
                    The current API allows any authenticated user to access this operation.
                    """
    )
    @ApiResponses({
            @ApiResponse(
                    responseCode = "200",
                    description = "Renter reviews retrieved successfully"
            ),
            @ApiResponse(
                    responseCode = "400",
                    description = "Pagination parameters are invalid",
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
                    responseCode = "404",
                    description = "The specified renter was not found",
                    content = @Content(
                            mediaType = "application/json",
                            schema = @Schema(implementation = ExceptionResponse.class)
                    )
            )
    })
    @GetMapping("/renter/{renterId}")
    public ResponseEntity<Page<RenterReviewResponseDTO>> getReviewsByRenter(
            @Parameter(
                    description = "Identifier of the renter who received the reviews",
                    example = "21"
            )
            @PathVariable
            Long renterId,

            @Parameter(
                    description = "Zero-based page index",
                    example = "0"
            )
            @RequestParam(defaultValue = "0")
            @Min(value = 0, message = "Page must be zero or greater")
            int page,

            @Parameter(
                    description = "Number of reviews returned per page, from 1 to 100",
                    example = "10"
            )
            @RequestParam(defaultValue = "10")
            @Min(value = 1, message = "Page size must be at least 1")
            @Max(value = 100, message = "Page size must not exceed 100")
            int size
    ) {
        return ResponseEntity.ok(renterReviewService.getReviewsByRenter(renterId, page, size));
    }

    @Operation(
            summary = "Get my written renter reviews",
            description = "Returns renter reviews written by the authenticated car owner, ordered from newest to oldest."
    )
    @ApiResponses({
            @ApiResponse(
                    responseCode = "200",
                    description = "Authenticated user's written renter reviews retrieved successfully"
            ),
            @ApiResponse(
                    responseCode = "400",
                    description = "Pagination parameters are invalid",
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
            )
    })
    @GetMapping("/my-reviews")
    public ResponseEntity<Page<RenterReviewResponseDTO>> getMyWrittenReviews(
            @AuthenticationPrincipal
            User user,

            @Parameter(
                    description = "Zero-based page index",
                    example = "0"
            )
            @RequestParam(defaultValue = "0")
            @Min(value = 0, message = "Page must be zero or greater")
            int page,

            @Parameter(
                    description = "Number of reviews returned per page, from 1 to 100",
                    example = "10"
            )
            @RequestParam(defaultValue = "10")
            @Min(value = 1, message = "Page size must be at least 1")
            @Max(value = 100, message = "Page size must not exceed 100")
            int size
    ) {
        return ResponseEntity.ok(renterReviewService.getReviewsWrittenByOwner(user.getId(), page, size));
    }

    @Operation(
            summary = "Get my renter review for a rental",
            description = "Returns the authenticated car owner's renter review associated with a specific rental."
    )
    @ApiResponses({
            @ApiResponse(
                    responseCode = "200",
                    description = "Renter review retrieved successfully",
                    content = @Content(
                            mediaType = "application/json",
                            schema = @Schema(implementation = RenterReviewResponseDTO.class)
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
                    responseCode = "404",
                    description = "The authenticated user has no renter review for this rental",
                    content = @Content(
                            mediaType = "application/json",
                            schema = @Schema(implementation = ExceptionResponse.class)
                    )
            )
    })
    @GetMapping("/my-reviews/{rentalId}")
    public ResponseEntity<RenterReviewResponseDTO> getMyReviewForRental(
            @Parameter(
                    description = "Identifier of the rental",
                    example = "108"
            )
            @PathVariable
            Long rentalId,

            @AuthenticationPrincipal
            User user
    ) {
        return ResponseEntity.ok(renterReviewService.getOwnerReviewForRental(rentalId, user.getId()));
    }
}
