package com.driftify.model;

import com.driftify.model.enumeration.UnavailabilityReason;
import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;

import java.time.LocalDate;
import java.time.LocalDateTime;

@Entity
@Table(
        name = "car_availability",
        uniqueConstraints = @UniqueConstraint(
                name = "uq_car_unavailable_date",
                columnNames = {"car_id", "unavailable_date"}
        )
)
@NoArgsConstructor
@AllArgsConstructor
@Getter
@Setter
@Builder
public class CarAvailability {

    @Id
    @GeneratedValue(strategy = GenerationType.AUTO)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(
            name = "car_id",
            nullable = false,
            foreignKey = @ForeignKey(name = "fk_car_availability_car")
    )
    private Car car;

    @Column(nullable = false)
    private LocalDate unavailableDate;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private UnavailabilityReason reason;

    @CreationTimestamp
    @Column(nullable = false, updatable = false)
    private LocalDateTime createdAt;
}