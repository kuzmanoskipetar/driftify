package com.driftify.car.listing.dto;

import com.driftify.car.listing.model.enumeration.FuelType;
import com.driftify.car.listing.model.enumeration.Transmission;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import lombok.*;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Map;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class CarRequestDTO {
    @NotBlank(message = "Brand is required")
    private String brand;

    @NotBlank(message = "Model is required")
    private String model;

    @NotBlank(message = "Category is required")
    private String category;

    @NotNull(message = "Mileage is required")
    @Min(value = 0, message = "Mileage cannot be negative")
    private Integer mileage;

    @NotNull(message = "Seating capacity is required")
    @Min(value = 1, message = "Seating capacity must be at least 1")
    @Max(value = 10, message = "Seating capacity cannot exceed 10")
    private Integer seatingCapacity;

    @NotNull(message = "First registration date is required")
    @PastOrPresent(message = "First registration date cannot be in the future")
    private LocalDate firstRegistration;

    @NotNull(message = "Number of doors is required")
    @Min(value = 2, message = "Number of doors must be at least 2")
    @Max(value = 5, message = "Number of doors cannot exceed 5")
    private Integer numberOfDoors;

    @NotNull(message = "Fuel type is required")
    private FuelType fuelType;

    @NotNull(message = "Transmission is required")
    private Transmission transmission;

    @NotNull(message = "Fuel consumption is required")
    @DecimalMin(value = "0.0", message = "Fuel consumption cannot be negative")
    private Double fuelConsumption;

    @NotNull(message = "Daily rate is required")
    @DecimalMin(value = "0.0", inclusive = false, message = "Daily rate must be greater than zero")
    private BigDecimal dailyRate;

    @Size(max = 1000, message = "Description cannot exceed 1000 characters")
    private String description;

    @NotNull(message = "Additional features are required")
    private Map<String, Boolean> additionalFeatures;

    @NotNull(message = "Location is required")
    @Valid
    private AddressDTO location;
}
