package com.driftify.car.listing.dto;

import com.driftify.car.listing.model.enumeration.FuelType;
import com.driftify.car.listing.model.enumeration.Transmission;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import lombok.*;

import java.math.BigDecimal;
import java.util.Map;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class CarUpdateDTO {
    @Pattern(regexp = ".*\\S.*", message = "Brand must not be blank")
    private String brand;

    @Pattern(regexp = ".*\\S.*", message = "Model must not be blank")
    private String model;

    @Pattern(regexp = ".*\\S.*", message = "Category must not be blank")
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

    @DecimalMin(value = "0.0", message = "Fuel consumption cannot be negative")
    private Double fuelConsumption;

    @DecimalMin(value = "0.0", inclusive = false, message = "Daily rate must be greater than zero")
    private BigDecimal dailyRate;

    @Size(max = 1000, message = "Description cannot exceed 1000 characters")
    private String description;

    private Map<String, Boolean> additionalFeatures;

    @Valid
    private AddressDTO location;
}

