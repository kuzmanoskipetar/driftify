package com.driftify.review.controller;

import com.driftify.exception.handler.ExceptionResponse;
import com.driftify.user.model.User;
import com.driftify.review.dto.CarReviewRequestDTO;
import com.driftify.review.dto.CarReviewResponseDTO;
import com.driftify.review.service.CarReviewService;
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
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;

import java.net.URI;

import static com.driftify.config.OpenApiConfig.BEARER_AUTH_SCHEME;

@RestController
@RequestMapping("/reviews")
@RequiredArgsConstructor
@Validated
@Tag(
        name = "Car Reviews",
        description = "Car-review creation and retrieval operations."
)
public class CarReviewController {
    private final CarReviewService carReviewService;

    @Operation(
            summary = "Review a rented car",
            description = """
                    Creates one car review for a completed rental. Only the renter involved
                    in that rental may create the review. A separate completed rental of the
                    same car may receive another review.
                    """
    )
    @SecurityRequirement(name = BEARER_AUTH_SCHEME)
    @ApiResponses({
            @ApiResponse(
                    responseCode = "201",
                    description = "Car review created successfully",
                    headers = @Header(
                            name = "Location",
                            description = "URI of the authenticated user's review for the rental"
                    ),
                    content = @Content(
                            mediaType = "application/json",
                            schema = @Schema(implementation = CarReviewResponseDTO.class)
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
                    description = "The authenticated user is not eligible to review this rental",
                    content = @Content(
                            mediaType = "application/json",
                            schema = @Schema(implementation = ExceptionResponse.class)
                    )
            ),
            @ApiResponse(
                    responseCode = "404",
                    description = "The rental, user, or associated car was not found",
                    content = @Content(
                            mediaType = "application/json",
                            schema = @Schema(implementation = ExceptionResponse.class)
                    )
            ),
            @ApiResponse(
                    responseCode = "409",
                    description = "A car review already exists for this rental",
                    content = @Content(
                            mediaType = "application/json",
                            schema = @Schema(implementation = ExceptionResponse.class)
                    )
            )
    })
    @PostMapping
    public ResponseEntity<CarReviewResponseDTO> createReview(
            @Valid @RequestBody CarReviewRequestDTO carReviewRequestDTO,
            @AuthenticationPrincipal User user
    ) {
        CarReviewResponseDTO createdReview = carReviewService.createReview(user.getId(), carReviewRequestDTO);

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
            summary = "Get reviews for a car",
            description = """
                    Returns reviews for an active car listing, ordered from newest to oldest.
                    Reviews of deleted listings are retained historically but are not publicly browsable.
                    """
    )
    @ApiResponses({
            @ApiResponse(
                    responseCode = "200",
                    description = "Car reviews retrieved successfully"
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
                    responseCode = "404",
                    description = "Active car listing was not found",
                    content = @Content(
                            mediaType = "application/json",
                            schema = @Schema(implementation = ExceptionResponse.class)
                    )
            )
    })
    @GetMapping("/car/{carId}")
    public ResponseEntity<Page<CarReviewResponseDTO>> getReviewsByCar(
            @Parameter(
                    description = "Identifier of the reviewed car",
                    example = "42"
            )
            @PathVariable
            Long carId,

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
        return ResponseEntity.ok(carReviewService.getReviewsByCar(carId, page, size));
    }

    @Operation(
            summary = "Get reviews written by a user",
            description = "Returns car reviews written by a specified user. This operation is restricted to administrators."
    )
    @SecurityRequirement(name = BEARER_AUTH_SCHEME)
    @ApiResponses({
            @ApiResponse(
                    responseCode = "200",
                    description = "User's written car reviews retrieved successfully"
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
                    responseCode = "403",
                    description = "Administrator authority is required",
                    content = @Content(
                            mediaType = "application/json",
                            schema = @Schema(implementation = ExceptionResponse.class)
                    )
            ),
            @ApiResponse(
                    responseCode = "404",
                    description = "The specified user was not found",
                    content = @Content(
                            mediaType = "application/json",
                            schema = @Schema(implementation = ExceptionResponse.class)
                    )
            )
    })
    @GetMapping("/user/{reviewerId}")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<Page<CarReviewResponseDTO>> getReviewsByReviewer(
            @Parameter(
                    description = "Identifier of the user who wrote the reviews",
                    example = "21"
            )
            @PathVariable
            Long reviewerId,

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
        return ResponseEntity.ok(carReviewService.getReviewsByReviewer(reviewerId, page, size));
    }

    @Operation(
            summary = "Get my car reviews",
            description = "Returns car reviews written by the authenticated user, ordered from newest to oldest."
    )
    @SecurityRequirement(name = BEARER_AUTH_SCHEME)
    @ApiResponses({
            @ApiResponse(
                    responseCode = "200",
                    description = "Authenticated user's car reviews retrieved successfully"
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
    public ResponseEntity<Page<CarReviewResponseDTO>> getMyReviews(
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
        return ResponseEntity.ok(carReviewService.getReviewsByReviewer(user.getId(), page, size));
    }

    @Operation(
            summary = "Get my car review for a rental",
            description = "Returns the authenticated user's car review associated with a specific rental."
    )
    @SecurityRequirement(name = BEARER_AUTH_SCHEME)
    @ApiResponses({
            @ApiResponse(
                    responseCode = "200",
                    description = "Car review retrieved successfully",
                    content = @Content(
                            mediaType = "application/json",
                            schema = @Schema(implementation = CarReviewResponseDTO.class)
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
                    description = "The authenticated user has no car review for this rental",
                    content = @Content(
                            mediaType = "application/json",
                            schema = @Schema(implementation = ExceptionResponse.class)
                    )
            )
    })
    @GetMapping("/my-reviews/{rentalId}")
    public ResponseEntity<CarReviewResponseDTO> getMyReviewForRental(
            @Parameter(
                    description = "Identifier of the reviewed rental",
                    example = "108"
            )
            @PathVariable
            Long rentalId,

            @AuthenticationPrincipal
            User user
    ) {
        return ResponseEntity.ok(carReviewService.getReviewByRentalAndUser(rentalId, user.getId()));
    }
}
