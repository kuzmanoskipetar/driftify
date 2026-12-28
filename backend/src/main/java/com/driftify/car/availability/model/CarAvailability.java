package com.driftify.car.availability.model;

import com.driftify.infrastructure.persistence.audit.CreationAuditedEntity;
import com.driftify.car.availability.model.enumeration.UnavailabilityReason;
import com.driftify.car.listing.model.Car;
import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDate;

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
public class CarAvailability extends CreationAuditedEntity {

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

}
