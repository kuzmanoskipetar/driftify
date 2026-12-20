package com.driftify.car.availability.controller;

import com.driftify.exception.handler.ExceptionResponse;
import com.driftify.user.model.User;
import com.driftify.car.availability.dto.CarAvailabilityBlockResponseDTO;
import com.driftify.car.availability.dto.CarAvailabilityConflictPreviewResponseDTO;
import com.driftify.car.availability.dto.CarAvailabilityRequestDTO;
import com.driftify.car.availability.dto.AvailabilityConflictRentalResponseDTO;
import com.driftify.car.availability.service.CarAvailabilityService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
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
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;

import static com.driftify.config.OpenApiConfig.BEARER_AUTH_SCHEME;

@RestController
@RequestMapping("/cars/{carId}/availability")
@RequiredArgsConstructor
@Tag(
        name = "Car Availability",
        description = "Owner-managed car availability operations."
)
@SecurityRequirement(name = BEARER_AUTH_SCHEME)
public class CarAvailabilityController {

    private final CarAvailabilityService availabilityService;

    @Operation(
            summary = "Preview availability conflicts",
            description = """
                    Counts pending rental requests that currently overlap a proposed owner-managed
                    availability block. The preview does not reserve dates or change rental statuses.
                    The block request revalidates the latest state before applying any changes.
                    """
    )
    @ApiResponses({
            @ApiResponse(
                    responseCode = "200",
                    description = "Conflict preview calculated successfully"
            ),
            @ApiResponse(
                    responseCode = "400",
                    description = "The request is invalid or attempts to use the system-managed RENTED reason",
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
                    description = "The authenticated user does not own the car",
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
            ),
            @ApiResponse(
                    responseCode = "409",
                    description = "One or more requested dates are already unavailable",
                    content = @Content(
                            mediaType = "application/json",
                            schema = @Schema(implementation = ExceptionResponse.class)
                    )
            )
    })
    @PostMapping("/block/preview")
    public ResponseEntity<CarAvailabilityConflictPreviewResponseDTO> previewBlockConflicts(
            @Parameter(
                    description = "Identifier of the car whose date block will be previewed",
                    example = "42"
            )
            @PathVariable
            Long carId,

            @RequestBody @Valid
            CarAvailabilityRequestDTO requestDTO,

            @AuthenticationPrincipal
            User user
    ) {
        return ResponseEntity.ok(availabilityService.previewBlockConflicts(carId, user.getId(), requestDTO));
    }

    @Operation(
            summary = "Inspect availability conflicts",
            description = """
                    Returns a paginated live snapshot of pending rental requests that currently
                    overlap a proposed owner-managed availability block. The result does not lock
                    the car or reserve dates and may differ from an earlier count preview.
                    """
    )
    @ApiResponses({
            @ApiResponse(
                    responseCode = "200",
                    description = "Affected pending rental requests retrieved successfully"
            ),
            @ApiResponse(
                    responseCode = "400",
                    description = "The request or pagination parameters are invalid",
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
                    description = "The authenticated user does not own the car",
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
            ),
            @ApiResponse(
                    responseCode = "409",
                    description = "One or more requested dates are already unavailable",
                    content = @Content(
                            mediaType = "application/json",
                            schema = @Schema(implementation = ExceptionResponse.class)
                    )
            )
    })
    @PostMapping("/block/preview/requests")
    public ResponseEntity<Page<AvailabilityConflictRentalResponseDTO>> getBlockConflictDetails(
            @Parameter(
                    description = "Identifier of the car whose affected requests will be inspected",
                    example = "42"
            )
            @PathVariable
            Long carId,

            @RequestBody @Valid
            CarAvailabilityRequestDTO requestDTO,

            @Parameter(
                    description = "Zero-based page index",
                    example = "0"
            )
            @RequestParam(defaultValue = "0")
            @Min(value = 0, message = "Page must be zero or greater")
            int page,

            @Parameter(
                    description = "Number of requests returned per page, from 1 to 100",
                    example = "10"
            )
            @RequestParam(defaultValue = "10")
            @Min(value = 1, message = "Page size must be at least 1")
            @Max(value = 100, message = "Page size must not exceed 100")
            int size,

            @AuthenticationPrincipal
            User user
    ) {
        return ResponseEntity.ok(availabilityService.getBlockConflictDetails(
                carId,
                user.getId(),
                requestDTO,
                page,
                size
        ));
    }

    @Operation(
            summary = "Block car dates",
            description = """
                    Marks every date in the half-open interval [startDate, endDate) as unavailable.
                    Only the car owner may block dates. RENTED availability is system-managed and
                    cannot be created manually. Overlapping pending rental requests become unavailable.
                    """
    )
    @ApiResponses({
            @ApiResponse(
                    responseCode = "200",
                    description = "Dates blocked successfully"
            ),
            @ApiResponse(
                    responseCode = "400",
                    description = "The request is invalid or attempts to use the system-managed RENTED reason",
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
                    description = "The authenticated user does not own the car",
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
            ),
            @ApiResponse(
                    responseCode = "409",
                    description = "One or more requested dates are already unavailable",
                    content = @Content(
                            mediaType = "application/json",
                            schema = @Schema(implementation = ExceptionResponse.class)
                    )
            )
    })
    @PostMapping("/block")
    public ResponseEntity<CarAvailabilityBlockResponseDTO> blockDates(
            @Parameter(
                    description = "Identifier of the car whose dates will be blocked",
                    example = "42"
            )
            @PathVariable
            Long carId,

            @RequestBody @Valid
            CarAvailabilityRequestDTO requestDTO,

            @AuthenticationPrincipal
            User user
    ) {
        return ResponseEntity.ok(availabilityService.blockCarDates(carId, user.getId(), requestDTO));
    }

    @Operation(
            summary = "Unblock car dates",
            description = """
                    Removes owner-managed availability records from the half-open interval
                    [startDate, endDate). Rental-managed dates cannot be manually unblocked.
                    Previously closed rental requests are not restored automatically.
                    """
    )
    @ApiResponses({
            @ApiResponse(
                    responseCode = "204",
                    description = "Dates unblocked successfully"
            ),
            @ApiResponse(
                    responseCode = "400",
                    description = "The date range is invalid or contains rental-managed dates",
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
                    description = "The authenticated user does not own the car",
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
            ),
            @ApiResponse(
                    responseCode = "409",
                    description = "The requested period does not contain unavailable dates",
                    content = @Content(
                            mediaType = "application/json",
                            schema = @Schema(implementation = ExceptionResponse.class)
                    )
            )
    })
    @DeleteMapping("/unblock")
    public ResponseEntity<Void> unblockDates(
            @Parameter(
                    description = "Identifier of the car whose dates will be unblocked",
                    example = "42"
            )
            @PathVariable
            Long carId,

            @Parameter(
                    description = "Inclusive first date to unblock",
                    example = "2026-11-12"
            )
            @RequestParam(name = "startDate")
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
            LocalDate startDate,

            @Parameter(
                    description = "Exclusive end of the date range",
                    example = "2026-11-15"
            )
            @RequestParam(name = "endDate")
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
            LocalDate endDate,

            @AuthenticationPrincipal
            User user
    ) {
        availabilityService.unblockCarDates(carId, user.getId(), startDate, endDate);
        return ResponseEntity.noContent().build();
    }
}
