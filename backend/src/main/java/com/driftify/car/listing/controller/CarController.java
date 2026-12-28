package com.driftify.car.listing.controller;

import com.driftify.exception.handler.ExceptionResponse;
import com.driftify.user.model.User;
import com.driftify.car.listing.dto.CarRequestDTO;
import com.driftify.car.listing.dto.CarResponseDTO;
import com.driftify.car.listing.dto.CarUpdateDTO;
import com.driftify.car.listing.model.enumeration.SortField;
import com.driftify.car.listing.service.CarService;
import com.driftify.util.PageableFactory;
import io.swagger.v3.oas.annotations.Operation;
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
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;

import java.net.URI;

import static com.driftify.config.OpenApiConfig.BEARER_AUTH_SCHEME;

@RestController
@RequestMapping("/cars")
@RequiredArgsConstructor
@Validated
@Tag(
        name = "Cars",
        description = "Car listing creation, retrieval, modification, and deletion operations."
)
public class CarController {

    private final CarService carService;

    @Operation(
            summary = "Create a car listing",
            description = "Creates a new car listing owned by the authenticated user."
    )
    @SecurityRequirement(name = BEARER_AUTH_SCHEME)
    @ApiResponses({
            @ApiResponse(
                    responseCode = "201",
                    description = "Car listing created successfully",
                    content = @Content(
                            mediaType = "application/json",
                            schema = @Schema(implementation = CarResponseDTO.class)
                    )
            ),
            @ApiResponse(
                    responseCode = "400",
                    description = "Request validation failed",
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
    @PostMapping
    public ResponseEntity<CarResponseDTO> createCar(
            @RequestBody @Valid CarRequestDTO carRequestDTO,
            @AuthenticationPrincipal User user
    ) {
        CarResponseDTO createdCar = carService.createCar(user.getId(), carRequestDTO);

        URI createdCarLocation = ServletUriComponentsBuilder
                .fromCurrentRequest()
                .path("/{carId}")
                .buildAndExpand(createdCar.getId())
                .toUri();

        return ResponseEntity
                .created(createdCarLocation)
                .body(createdCar);
    }

    @Operation(
            summary = "Delete a car listing",
            description = "Soft-deletes a car listing owned by the authenticated user."
    )
    @SecurityRequirement(name = BEARER_AUTH_SCHEME)
    @ApiResponses({
            @ApiResponse(
                    responseCode = "204",
                    description = "Car listing deleted successfully"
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
            )
    })
    @DeleteMapping("/{carId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteCar(
            @PathVariable Long carId,
            @AuthenticationPrincipal User user
    ) {
        carService.deleteCar(user.getId(), carId);
    }

    @Operation(
            summary = "Get active car listings",
            description = "Returns a paginated and sorted collection of active car listings."
    )
    @ApiResponses({
            @ApiResponse(
                    responseCode = "200",
                    description = "Car listings retrieved successfully"
            ),
            @ApiResponse(
                    responseCode = "400",
                    description = "Pagination or sorting parameter is invalid",
                    content = @Content(
                            mediaType = "application/json",
                            schema = @Schema(implementation = ExceptionResponse.class)
                    )
            )
    })
    @GetMapping
    public ResponseEntity<Page<CarResponseDTO>> getAllCars(
            @RequestParam(name = "page", defaultValue = "0")
            @Min(value = 0, message = "Page must be zero or greater")
            int page,

            @RequestParam(name = "size", defaultValue = "10")
            @Min(value = 1, message = "Page size must be at least 1")
            @Max(value = 100, message = "Page size must not exceed 100")
            int size,

            @RequestParam(name = "sortBy", defaultValue = "created_at") SortField sortBy,
            @RequestParam(name = "direction", defaultValue = "desc") Sort.Direction direction
    ) {
        Pageable pageable = PageableFactory.jpa(page, size, sortBy, direction);

        return ResponseEntity.ok(carService.getAllCars(pageable));
    }

    @Operation(
            summary = "Get a car listing",
            description = "Returns one active car listing by its identifier."
    )
    @ApiResponses({
            @ApiResponse(
                    responseCode = "200",
                    description = "Car listing retrieved successfully",
                    content = @Content(
                            mediaType = "application/json",
                            schema = @Schema(implementation = CarResponseDTO.class)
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
    @GetMapping("/{carId}")
    public ResponseEntity<CarResponseDTO> getCarById(@PathVariable Long carId) {
        return ResponseEntity.ok(carService.getCarById(carId));
    }

    @Operation(
            summary = "Update a car listing",
            description = "Partially updates an active car listing owned by the authenticated user."
    )
    @SecurityRequirement(name = BEARER_AUTH_SCHEME)
    @ApiResponses({
            @ApiResponse(
                    responseCode = "200",
                    description = "Car listing updated successfully",
                    content = @Content(
                            mediaType = "application/json",
                            schema = @Schema(implementation = CarResponseDTO.class)
                    )
            ),
            @ApiResponse(
                    responseCode = "400",
                    description = "Request validation failed or no update fields were provided",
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
            )
    })
    @PatchMapping("/{carId}")
    public ResponseEntity<CarResponseDTO> updateCar(
            @PathVariable Long carId,
            @RequestBody @Valid CarUpdateDTO updateDTO,
            @AuthenticationPrincipal User user
    ) {
        return ResponseEntity.ok(carService.updateCar(carId, user.getId(), updateDTO));
    }
}
