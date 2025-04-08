package com.driftify.model.dto;

import lombok.*;
import org.springframework.format.annotation.DateTimeFormat;

import java.math.BigDecimal;
import java.time.LocalDate;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class CarSearchRequestDTO {
    private String location;

    @DateTimeFormat(pattern = "dd-MM-yyyy")
    private LocalDate startDate;

    @DateTimeFormat(pattern = "dd-MM-yyyy")
    private LocalDate endDate;

    private String brand;
    private String model;
    private String category;
    private String fuelType;
    private String transmission;
    private Integer minSeatingCapacity;
    private BigDecimal minPrice;
    private BigDecimal maxPrice;

    public boolean hasFilterParameters() {
        return brand != null || model != null || category != null ||
                fuelType != null || transmission != null || minSeatingCapacity != null ||
                minPrice != null || maxPrice != null;
    }
}
