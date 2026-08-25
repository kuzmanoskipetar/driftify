package com.driftify.model;

import com.driftify.model.embedded.Address;
import com.driftify.model.enumeration.FuelType;
import com.driftify.model.enumeration.Transmission;
import com.fasterxml.jackson.annotation.JsonIgnore;
import io.hypersistence.utils.hibernate.type.json.JsonType;
import jakarta.persistence.*;
import jakarta.validation.constraints.*;
import lombok.*;
import org.hibernate.annotations.BatchSize;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.Type;
import org.hibernate.annotations.UpdateTimestamp;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

@Entity
@Table(name = "cars")
@AllArgsConstructor
@NoArgsConstructor
@Getter
@Setter
@Builder
public class Car {
    @Id
    @GeneratedValue(strategy = GenerationType.AUTO)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(
            name = "user_id",
            nullable = false,
            foreignKey = @ForeignKey(name = "fk_cars_owner")
    )
    private User owner;

    @Column(nullable = false)
    private String brand;

    @Column(nullable = false)
    private String model;

    @Column(nullable = false)
    private String category;

    @Min(value = 0, message = "Mileage cannot be negative")
    @Column(nullable = false)
    private Integer mileage;

    @Min(value = 1, message = "Seating capacity must be at least 1")
    @Max(value = 10, message = "Seating capacity cannot exceed 10")
    @Column(nullable = false)
    private Integer seatingCapacity;

    @PastOrPresent(message = "First registration date cannot be in the future")
    @Column(nullable = false)
    private LocalDate firstRegistration;

    @Min(value = 2, message = "Number of doors must be at least 2")
    @Max(value = 5, message = "Number of doors cannot exceed 5")
    @Column(nullable = false)
    private Integer numberOfDoors;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private FuelType fuelType;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private Transmission transmission;

    @DecimalMin(value = "0.0", message = "Fuel consumption cannot be negative")
    @Column(nullable = false)
    private double fuelConsumption;

    @DecimalMin(value = "0.0", inclusive = false, message = "Daily rate must be greater than zero")
    @Column(nullable = false)
    private BigDecimal dailyRate;

    @Column(columnDefinition = "text")
    private String description;

    @Builder.Default
    @OneToMany(
            mappedBy = "car",
            cascade = CascadeType.ALL,
            orphanRemoval = true,
            fetch = FetchType.LAZY
    )
    @BatchSize(size = 50)
    @JsonIgnore
    private List<CarAvailability> availability = new ArrayList<>();

    @Type(JsonType.class)
    @Column(columnDefinition = "jsonb", nullable = false)
    private Map<String, Boolean> additionalFeatures;

    @Builder.Default
    @OneToMany(
            mappedBy = "car",
            cascade = CascadeType.ALL,
            orphanRemoval = true,
            fetch = FetchType.LAZY
    )
    @JsonIgnore
    private List<CarImage> images = new ArrayList<>();

    @Builder.Default
    @DecimalMin(value = "0.0", message = "Average rating cannot be negative")
    @DecimalMax(value = "5.0", message = "Average rating cannot exceed 5")
    @Column(nullable = false)
    private Double averageRating = 0.0;

    @Builder.Default
    @Min(value = 0, message = "Review count cannot be negative")
    @Column(nullable = false)
    private Long reviewCount = 0L;

    @Embedded
    private Address location;

    @CreationTimestamp
    @Column(nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @UpdateTimestamp
    @Column(insertable = false)
    private LocalDateTime updatedAt;

    @Column(name = "deleted_at")
    private LocalDateTime deletedAt;
}
