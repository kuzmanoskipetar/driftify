package com.driftify.car.listing.dto;

import com.driftify.car.availability.dto.CarAvailabilityDTO;

import lombok.*;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class CarResponseDTO {
    private Long id;
    private Long ownerId;
    private String brand;
    private String model;
    private String category;
    private Integer mileage;
    private Integer seatingCapacity;
    private LocalDate firstRegistration;
    private Integer numberOfDoors;
    private String fuelType;
    private String transmission;
    private Double fuelConsumption;
    private BigDecimal dailyRate;
    private String description;
    private Map<String, Boolean> additionalFeatures;
    private List<CarAvailabilityDTO> unavailableDates;
    private Double averageRating;
    private Long reviewCount;
    private Long primaryImageId;
    private String primaryImageUrl;
    private AddressDTO location;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}
