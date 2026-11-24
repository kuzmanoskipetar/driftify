package com.driftify.model;

import com.driftify.model.enumeration.PaymentCurrency;
import com.driftify.model.enumeration.PaymentProvider;
import com.driftify.model.enumeration.PaymentState;
import jakarta.persistence.*;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Entity
@Table(
        name = "payments",
        uniqueConstraints = {
                @UniqueConstraint(
                        name = "uq_payments_rental",
                        columnNames = "rental_id"
                )
        }
)
@NoArgsConstructor
@AllArgsConstructor
@Getter
@Setter
@Builder
public class Payment {

    @Id
    @GeneratedValue(strategy = GenerationType.AUTO)
    private Long id;

    @OneToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(
            name = "rental_id",
            nullable = false,
            foreignKey = @ForeignKey(name = "fk_payments_rental")
    )
    private Rental rental;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private PaymentState status;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 3)
    private PaymentCurrency currency;

    @Enumerated(EnumType.STRING)
    @Column(length = 50)
    private PaymentProvider provider;

    @Column(
            name = "provider_payment_id",
            length = 255
    )
    private String providerPaymentId;

    @Column(name = "payment_initiated_at")
    private LocalDateTime paymentInitiatedAt;

    @DecimalMin(
            value = "0.0",
            inclusive = false,
            message = "Gross payment amount must be greater than zero"
    )
    @Digits(
            integer = 10,
            fraction = 2,
            message = "Gross payment amount must have at most 10 integer digits and 2 decimal places"
    )
    @Column(
            name = "gross_amount",
            nullable = false,
            precision = 12,
            scale = 2
    )
    private BigDecimal grossAmount;

    @DecimalMin(
            value = "0.0",
            message = "Platform fee amount cannot be negative"
    )
    @Digits(
            integer = 10,
            fraction = 2,
            message = "Platform fee amount must have at most 10 integer digits and 2 decimal places"
    )
    @Column(
            name = "platform_fee_amount",
            nullable = false,
            precision = 12,
            scale = 2
    )
    private BigDecimal platformFeeAmount;

    @DecimalMin(
            value = "0.0",
            inclusive = false,
            message = "Owner amount must be greater than zero"
    )
    @Digits(
            integer = 10,
            fraction = 2,
            message = "Owner amount must have at most 10 integer digits and 2 decimal places"
    )
    @Column(
            name = "owner_amount",
            nullable = false,
            precision = 12,
            scale = 2
    )
    private BigDecimal ownerAmount;

    @Builder.Default
    @DecimalMin(
            value = "0.0",
            message = "Refunded amount cannot be negative"
    )
    @Digits(
            integer = 10,
            fraction = 2,
            message = "Refunded amount must have at most 10 integer digits and 2 decimal places"
    )
    @Column(
            name = "refunded_amount",
            nullable = false,
            precision = 12,
            scale = 2
    )
    private BigDecimal refundedAmount = BigDecimal.ZERO;

    @Column(name = "payment_due_at", nullable = false)
    private LocalDateTime paymentDueAt;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @Column(name = "status_updated_at", nullable = false)
    private LocalDateTime statusUpdatedAt;

    @Column(name = "paid_at")
    private LocalDateTime paidAt;

    @Column(name = "cancelled_at")
    private LocalDateTime cancelledAt;

    @Column(name = "provider_cancellation_checked_at")
    private LocalDateTime providerCancellationCheckedAt;

    @Column(name = "provider_cancelled_at")
    private LocalDateTime providerCancelledAt;

    @Column(name = "refunded_at")
    private LocalDateTime refundedAt;

    @Version
    @Column(nullable = false)
    private Long version;
}
