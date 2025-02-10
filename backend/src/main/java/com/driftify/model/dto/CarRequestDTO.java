package com.driftify.model.dto;

import jakarta.validation.constraints.*;
import lombok.Builder;
import lombok.Getter;
import lombok.Setter;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Map;

@Getter
@Setter
@Builder
public class CarRequestDTO {
    @NotBlank(message = "Brand is required")
    private String brand;

    @NotBlank(message = "Model is required")
    private String model;

    @NotNull(message = "Category is required")
    private String category;

    @NotNull(message = "Mileage is required")
    @Min(0)
    private Integer mileage;

    @NotNull(message = "Seating capacity is required")
    @Min(1)
    @Max(10)
    private Integer seatingCapacity;

    @NotNull(message = "First registration date is required")
    @Past(message = "First registration date must be in the past")
    private LocalDate firstRegistration;

    @NotNull(message = "Number of doors is required")
    @Min(2)
    @Max(5)
    private Integer numberOfDoors;

    @NotBlank(message = "Fuel type is required")
    private String fuelType;

    @NotBlank(message = "Transmission is required")
    private String transmission;

    @NotNull(message = "Fuel consumption is required")
    @DecimalMin("0.0")
    private double fuelConsumption;

    @NotNull(message = "Daily rate is required")
    @DecimalMin("0.0")
    private BigDecimal dailyRate;

    private String description;

    private Map<String, Boolean> additionalFeatures;
}
