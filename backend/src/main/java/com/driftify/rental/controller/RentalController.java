package com.driftify.rental.controller;

import com.driftify.exception.handler.ExceptionResponse;
import com.driftify.user.model.User;
import com.driftify.rental.dto.RentalRequestDTO;
import com.driftify.rental.dto.RentalResponseDTO;
import com.driftify.rental.dto.RentalStatusResponseDTO;
import com.driftify.rental.dto.RentalStatusUpdateDTO;
import com.driftify.rental.service.RentalService;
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
@RequestMapping("/rentals")
@RequiredArgsConstructor
@Validated
@Tag(
        name = "Rentals",
        description = "Rental request, history, retrieval, and lifecycle operations."
)
@SecurityRequirement(name = BEARER_AUTH_SCHEME)
public class RentalController {
    private final RentalService rentalService;

    @Operation(
            summary = "Create a rental request",
            description = """
                    Creates a pending rental request for an available car. The rental period uses
                    a half-open interval [startDate, endDate), where the start date is included and
                    the end date is the return date and is excluded from billing and availability.
                    Pickup opens at 14:00 on startDate and return is due at 10:00 on endDate.
                    A user cannot rent their own car.
                    """
    )
    @ApiResponses({
            @ApiResponse(
                    responseCode = "201",
                    description = "Rental request created successfully",
                    headers = @Header(
                            name = "Location",
                            description = "URI of the created rental"
                    ),
                    content = @Content(
                            mediaType = "application/json",
                            schema = @Schema(implementation = RentalResponseDTO.class)
                    )
            ),
            @ApiResponse(
                    responseCode = "400",
                    description = "Request validation failed, the rental period is invalid, or the user owns the car",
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
                    description = "The active car or authenticated user was not found",
                    content = @Content(
                            mediaType = "application/json",
                            schema = @Schema(implementation = ExceptionResponse.class)
                    )
            ),
            @ApiResponse(
                    responseCode = "409",
                    description = "The car is unavailable during one or more requested dates",
                    content = @Content(
                            mediaType = "application/json",
                            schema = @Schema(implementation = ExceptionResponse.class)
                    )
            )
    })
    @PostMapping
    public ResponseEntity<RentalResponseDTO> createRental(
            @RequestBody @Valid RentalRequestDTO rentalRequestDTO,
            @AuthenticationPrincipal User user
    ) {
        RentalResponseDTO createdRental = rentalService.createRental(user.getId(), rentalRequestDTO);

        URI createdRentalLocation = ServletUriComponentsBuilder
                .fromCurrentRequest()
                .path("/{rentalId}")
                .buildAndExpand(createdRental.getId())
                .toUri();

        return ResponseEntity
                .created(createdRentalLocation)
                .body(createdRental);
    }

    @Operation(
            summary = "Get my rentals as renter",
            description = "Returns rentals in which the authenticated user is the renter, ordered from newest to oldest."
    )
    @ApiResponses({
            @ApiResponse(
                    responseCode = "200",
                    description = "Renter history retrieved successfully"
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
    @GetMapping("/user")
    public ResponseEntity<Page<RentalResponseDTO>> getUserRentals(
            @AuthenticationPrincipal User user,

            @Parameter(
                    description = "Zero-based page index",
                    example = "0"
            )
            @RequestParam(defaultValue = "0")
            @Min(value = 0, message = "Page must be zero or greater")
            int page,

            @Parameter(
                    description = "Number of rentals returned per page, from 1 to 100",
                    example = "10"
            )
            @RequestParam(defaultValue = "10")
            @Min(value = 1, message = "Page size must be at least 1")
            @Max(value = 100, message = "Page size must not exceed 100")
            int size
    ) {
        return ResponseEntity.ok(rentalService.getUserRentals(user.getId(), page, size));
    }

    @Operation(
            summary = "Get my rentals as car owner",
            description = "Returns rentals involving cars owned by the authenticated user, ordered from newest to oldest."
    )
    @ApiResponses({
            @ApiResponse(
                    responseCode = "200",
                    description = "Owner rental history retrieved successfully"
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
    @GetMapping("/owner")
    public ResponseEntity<Page<RentalResponseDTO>> getOwnerRentals(
            @AuthenticationPrincipal User user,

            @Parameter(
                    description = "Zero-based page index",
                    example = "0"
            )
            @RequestParam(defaultValue = "0")
            @Min(value = 0, message = "Page must be zero or greater")
            int page,

            @Parameter(
                    description = "Number of rentals returned per page, from 1 to 100",
                    example = "10"
            )
            @RequestParam(defaultValue = "10")
            @Min(value = 1, message = "Page size must be at least 1")
            @Max(value = 100, message = "Page size must not exceed 100")
            int size
    ) {
        return ResponseEntity.ok(rentalService.getOwnerRentals(user.getId(), page, size));
    }

    @Operation(
            summary = "Get a rental",
            description = "Returns one rental when the authenticated user is either its renter or the car owner."
    )
    @ApiResponses({
            @ApiResponse(
                    responseCode = "200",
                    description = "Rental retrieved successfully",
                    content = @Content(
                            mediaType = "application/json",
                            schema = @Schema(implementation = RentalResponseDTO.class)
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
                    description = "The authenticated user is neither the renter nor the car owner",
                    content = @Content(
                            mediaType = "application/json",
                            schema = @Schema(implementation = ExceptionResponse.class)
                    )
            ),
            @ApiResponse(
                    responseCode = "404",
                    description = "The rental was not found",
                    content = @Content(
                            mediaType = "application/json",
                            schema = @Schema(implementation = ExceptionResponse.class)
                    )
            )
    })
    @GetMapping("/{rentalId}")
    public ResponseEntity<RentalResponseDTO> getRental(
            @Parameter(
                    description = "Identifier of the rental",
                    example = "108"
            )
            @PathVariable
            Long rentalId,

            @AuthenticationPrincipal User user
    ) {
        return ResponseEntity.ok(rentalService.getRentalById(user.getId(), rentalId));
    }

    @Operation(
            summary = "Update rental status",
            description = """
                    Applies an authorized rental lifecycle transition.

                    Owner-controlled transitions:
                    PENDING -> APPROVED or REJECTED
                    APPROVED -> PICKED_UP or CANCELLED
                    PICKED_UP -> RETURNED
                    RETURNED -> COMPLETED

                    The renter may cancel their own PENDING rental. An APPROVED rental may be
                    cancelled by its renter only before the day immediately preceding pickup.
                    Cancellation requests must include a cancellationReason and may include
                    cancellationDetails of up to 500 characters.

                    Approving a rental reserves its dates and makes overlapping pending requests
                    unavailable. Cancelling an approved rental releases its rental-managed dates.
                    If payment was already completed, the remaining refundable amount is queued
                    for refund after the cancellation transaction commits.

                    Returning a car before its scheduled end date does not reduce the agreed
                    rental price or automatically initiate a refund. Completing an early-returned
                    rental keeps the original payment amounts unchanged.
                    """
    )
    @ApiResponses({
            @ApiResponse(
                    responseCode = "200",
                    description = "Rental status updated successfully",
                    content = @Content(
                            mediaType = "application/json",
                            schema = @Schema(implementation = RentalStatusResponseDTO.class)
                    )
            ),
            @ApiResponse(
                    responseCode = "400",
                    description = "The transition, transition timing, or cancellation timing is invalid",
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
                    description = "The authenticated user is not authorized to apply the requested transition",
                    content = @Content(
                            mediaType = "application/json",
                            schema = @Schema(implementation = ExceptionResponse.class)
                    )
            ),
            @ApiResponse(
                    responseCode = "404",
                    description = "The rental, authenticated user, or active car was not found",
                    content = @Content(
                            mediaType = "application/json",
                            schema = @Schema(implementation = ExceptionResponse.class)
                    )
            ),
            @ApiResponse(
                    responseCode = "409",
                    description = "The car dates became unavailable before rental approval completed",
                    content = @Content(
                            mediaType = "application/json",
                            schema = @Schema(implementation = ExceptionResponse.class)
                    )
            )
    })
    @PatchMapping("/{rentalId}/status")
    public ResponseEntity<RentalStatusResponseDTO> updateRentalStatus(
            @Parameter(
                    description = "Identifier of the rental whose status will be updated",
                    example = "108"
            )
            @PathVariable
            Long rentalId,

            @RequestBody @Valid RentalStatusUpdateDTO updateDTO,
            @AuthenticationPrincipal User user
    ) {
        return ResponseEntity.ok(rentalService.updateRentalStatus(rentalId, user.getId(), updateDTO));
    }
}
