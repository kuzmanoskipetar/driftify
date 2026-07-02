package com.driftify.model.dto;

import com.driftify.model.enumeration.FuelType;
import com.driftify.model.enumeration.Transmission;
import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Size;
import lombok.*;

import java.math.BigDecimal;
import java.util.Map;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class CarUpdateDTO {
    private String brand;

    private String model;

    private String category;

    @Min(value = 0, message = "Mileage cannot be negative")
    private Integer mileage;

    @Min(value = 1, message = "Seating capacity must be at least 1")
    @Max(value = 10, message = "Seating capacity cannot exceed 10")
    private Integer seatingCapacity;

    @Min(value = 2, message = "Number of doors must be at least 2")
    @Max(value = 5, message = "Number of doors cannot exceed 5")
    private Integer numberOfDoors;

    private FuelType fuelType;

    private Transmission transmission;

    @DecimalMin(value = "0.0", message = "Fuel consumption must be positive")
    private Double fuelConsumption;

    @DecimalMin(value = "0.0", message = "Daily rate must be positive")
    private BigDecimal dailyRate;

    @Size(max = 1000, message = "Description cannot exceed 1000 characters")
    private String description;

    private Map<String, Boolean> additionalFeatures;

    @Valid
    private AddressDTO location;
}

