package com.driftify.rental.model;

import com.driftify.car.listing.model.Car;
import com.driftify.user.model.User;
import com.driftify.infrastructure.persistence.audit.CreationAuditedEntity;
import com.driftify.payment.model.enumeration.PaymentStatus;
import com.driftify.rental.model.enumeration.RentalStatus;
import jakarta.persistence.*;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Min;
import lombok.*;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

@Entity
@Table(name = "rentals")
@NoArgsConstructor
@AllArgsConstructor
@Getter
@Setter
@Builder
public class Rental extends CreationAuditedEntity {
    @Id
    @GeneratedValue(strategy = GenerationType.AUTO)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(
            name = "car_id",
            nullable = false,
            foreignKey = @ForeignKey(name = "fk_rentals_car")
    )
    private Car car;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(
            name = "renter_id",
            nullable = false,
            foreignKey = @ForeignKey(name = "fk_rentals_renter")
    )
    private User renter;

    @Column(nullable = false)
    private LocalDate startDate;

    @Column(nullable = false)
    private LocalDate endDate;

    @Column(name = "scheduled_pickup_at", nullable = false)
    private LocalDateTime scheduledPickupAt;

    @Column(name = "scheduled_return_at", nullable = false)
    private LocalDateTime scheduledReturnAt;

    @Builder.Default
    @Column(nullable = false)
    @Enumerated(EnumType.STRING)
    private RentalStatus status = RentalStatus.PENDING;

    @DecimalMin(
            value = "0.0",
            inclusive = false,
            message = "Daily rate must be greater than zero"
    )
    @Column(nullable = false)
    private BigDecimal dailyRate;

    @Min(value = 1, message = "Total rental days must be at least 1")
    @Column(nullable = false)
    private Long totalDays;

    @DecimalMin(
            value = "0.0",
            inclusive = false,
            message = "Total price must be greater than zero"
    )
    @Column(nullable = false)
    private BigDecimal totalPrice;

    @Builder.Default
    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private PaymentStatus paymentStatus = PaymentStatus.PENDING;

    @Column(name = "status_updated_at")
    private LocalDateTime statusUpdatedAt;

    @Column(name = "picked_up_at")
    private LocalDateTime pickedUpAt;

    @Column(name = "returned_at")
    private LocalDateTime returnedAt;

    @Column(name = "completed_at")
    private LocalDateTime completedAt;
}
