package com.driftify.model;

import com.driftify.model.enumeration.PaymentStatus;
import com.driftify.model.enumeration.RentalStatus;
import jakarta.persistence.*;
import jakarta.validation.constraints.Min;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;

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
public class Rental {
    @Id
    @GeneratedValue(strategy = GenerationType.AUTO)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "car_id", nullable = false)
    private Car car;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "renter_id", nullable = false)
    private User renter;

    @Column(nullable = false)
    private LocalDate startDate;

    @Column(nullable = false)
    private LocalDate endDate;

    @Column(nullable = false)
    @Enumerated(EnumType.STRING)
    private RentalStatus status = RentalStatus.PENDING;

    @Column(nullable = false)
    private BigDecimal dailyRate;

    @Min(1)
    @Column(nullable = false)
    private Integer totalDays;

    @Column(nullable = false)
    private BigDecimal totalPrice;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private PaymentStatus paymentStatus = PaymentStatus.PENDING;

    @CreationTimestamp
    private LocalDateTime createdAt;

//    TODO: Uncomment this when the review feature is implemented
//    @OneToOne(mappedBy = "rental", cascade = CascadeType.ALL)
//    private Review review;

    @PrePersist
    public void calculateTotalPrice() {
        if (totalDays != null && dailyRate != null) {
            this.totalPrice = dailyRate.multiply(BigDecimal.valueOf(totalDays));
        }
    }
}