package com.driftify.model.dto;

import com.driftify.model.enumeration.FuelType;
import com.driftify.model.enumeration.Transmission;
import com.driftify.validation.annotation.ValidDateRange;
import com.driftify.validation.annotation.ValidPriceRange;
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
    private String location;

    @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
    private LocalDate startDate;

    @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
    private LocalDate endDate;

    private String brand;
    private String model;
    private String category;
    private FuelType fuelType;
    private Transmission transmission;

    @Min(value = 1, message = "Minimum seating capacity must be at least 1")
    private Integer minSeatingCapacity;

    @PositiveOrZero(message = "Minimum price cannot be negative")
    private BigDecimal minPrice;

    @PositiveOrZero(message = "Maximum price cannot be negative")
    private BigDecimal maxPrice;
}
