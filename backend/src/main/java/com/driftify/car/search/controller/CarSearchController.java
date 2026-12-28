package com.driftify.car.search.controller;

import com.driftify.exception.handler.ExceptionResponse;
import com.driftify.car.listing.dto.CarResponseDTO;
import com.driftify.car.search.dto.CarSearchRequestDTO;
import com.driftify.car.listing.model.enumeration.SortField;
import com.driftify.car.search.service.CarSearchService;
import com.driftify.util.PageableFactory;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import lombok.RequiredArgsConstructor;
import org.springdoc.core.annotations.ParameterObject;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.http.ResponseEntity;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/cars/search")
@RequiredArgsConstructor
@Validated
@Tag(
        name = "Car Search",
        description = "Public car search and filtering operations."
)
public class CarSearchController {
    private final CarSearchService carSearchService;

    @Operation(
            summary = "Search available cars",
            description = """
                    Returns a paginated collection of active cars matching the supplied filters.
                    Search filters are optional. When rental dates are provided, both startDate
                    and endDate are required and use a half-open interval: [startDate, endDate).
                    """
    )
    @ApiResponses({
            @ApiResponse(
                    responseCode = "200",
                    description = "Matching cars retrieved successfully"
            ),
            @ApiResponse(
                    responseCode = "400",
                    description = "A search, pagination, sorting, enum, date, or price parameter is invalid",
                    content = @Content(
                            mediaType = "application/json",
                            schema = @Schema(implementation = ExceptionResponse.class)
                    )
            )
    })
    @GetMapping
    public ResponseEntity<Page<CarResponseDTO>> searchCars(
            @Valid
            @ParameterObject
            @ModelAttribute
            CarSearchRequestDTO searchRequest,

            @RequestParam(name = "page", defaultValue = "0")
            @Min(value = 0, message = "Page must be zero or greater")
            @Parameter(
                    description = "Zero-based page index",
                    example = "0"
            )
            int page,

            @RequestParam(name = "size", defaultValue = "10")
            @Min(value = 1, message = "Page size must be at least 1")
            @Max(value = 100, message = "Page size must not exceed 100")
            @Parameter(
                    description = "Number of cars returned per page, from 1 to 100",
                    example = "10"
            )
            int size,

            @RequestParam(name = "sortBy", defaultValue = "average_rating")
            @Parameter(
                    description = "Field used to sort search results",
                    example = "average_rating",
                    schema = @Schema(
                            allowableValues = {
                                    "created_at",
                                    "first_registration",
                                    "fuel_consumption",
                                    "daily_rate",
                                    "mileage",
                                    "average_rating"
                            }
                    )
            )
            SortField sortBy,

            @RequestParam(name = "direction", defaultValue = "desc")
            @Parameter(
                    description = "Sort direction",
                    example = "desc",
                    schema = @Schema(
                            allowableValues = {
                                    "asc",
                                    "desc"
                            }
                    )
            )
            Sort.Direction direction
    ) {
        Pageable pageable = PageableFactory.sql(page, size, sortBy, direction);

        return ResponseEntity.ok(carSearchService.searchCars(searchRequest, pageable));
    }
}
