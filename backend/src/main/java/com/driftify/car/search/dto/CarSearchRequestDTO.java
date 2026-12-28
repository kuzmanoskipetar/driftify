package com.driftify.car.search.dto;

import com.driftify.car.listing.model.enumeration.FuelType;
import com.driftify.car.listing.model.enumeration.Transmission;
import com.driftify.car.search.validation.annotation.ValidDateRange;
import com.driftify.car.search.validation.annotation.ValidPriceRange;
import io.swagger.v3.oas.annotations.Parameter;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.PositiveOrZero;
import lombok.*;
import org.springframework.format.annotation.DateTimeFormat;

import java.math.BigDecimal;
import java.time.LocalDate;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
@ValidDateRange
@ValidPriceRange
public class CarSearchRequestDTO {
    @Parameter(
            description = "Approximate city or country search",
            example = "Munich"
    )
    private String location;

    @Parameter(
            description = "Inclusive rental pickup date; must be provided together with endDate",
            example = "2026-11-12"
    )
    @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
    private LocalDate startDate;

    @Parameter(
            description = "Exclusive rental return date; must be after startDate",
            example = "2026-11-15"
    )
    @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
    private LocalDate endDate;

    @Parameter(
            description = "Exact brand match, ignoring letter case",
            example = "BMW"
    )
    private String brand;

    @Parameter(
            description = "Partial model match, ignoring letter case",
            example = "Series"
    )
    private String model;

    @Parameter(
            description = "Exact category match, ignoring letter case",
            example = "sedan"
    )
    private String category;

    @Parameter(
            description = "Required fuel type",
            example = "diesel"
    )
    private FuelType fuelType;

    @Parameter(
            description = "Required transmission type",
            example = "automatic"
    )
    private Transmission transmission;

    @Parameter(
            description = "Minimum number of passenger seats",
            example = "5"
    )
    @Min(value = 1, message = "Minimum seating capacity must be at least 1")
    private Integer minSeatingCapacity;

    @Parameter(
            description = "Minimum inclusive daily rental price",
            example = "40.00"
    )
    @PositiveOrZero(message = "Minimum price cannot be negative")
    private BigDecimal minPrice;

    @Parameter(
            description = "Maximum inclusive daily rental price",
            example = "120.00"
    )
    @PositiveOrZero(message = "Maximum price cannot be negative")
    private BigDecimal maxPrice;
}
