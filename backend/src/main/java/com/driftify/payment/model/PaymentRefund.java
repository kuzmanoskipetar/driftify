package com.driftify.payment.model;

import com.driftify.payment.model.enumeration.PaymentCurrency;
import com.driftify.payment.model.enumeration.PaymentProvider;
import com.driftify.payment.model.enumeration.RefundState;
import jakarta.persistence.*;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Entity
@Table(
        name = "payment_refunds",
        uniqueConstraints = {
                @UniqueConstraint(
                        name = "uq_payment_refunds_provider_reference",
                        columnNames = {"provider", "provider_refund_id"}
                )
        }
)
@NoArgsConstructor
@AllArgsConstructor
@Getter
@Setter
@Builder
public class PaymentRefund {

    @Id
    @GeneratedValue(
            strategy = GenerationType.SEQUENCE,
            generator = "payment_refunds_generator"
    )
    @SequenceGenerator(
            name = "payment_refunds_generator",
            sequenceName = "payment_refunds_seq"
    )
    private Long id;

    @NotNull
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(
            name = "payment_id",
            nullable = false,
            updatable = false,
            foreignKey = @ForeignKey(name = "fk_payment_refunds_payment")
    )
    private Payment payment;

    @NotNull
    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 50, updatable = false)
    private PaymentProvider provider;

    @Size(max = 255)
    @Column(name = "provider_refund_id")
    private String providerRefundId;

    @NotNull
    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private RefundState status;

    @NotNull
    @DecimalMin(
            value = "0.0",
            inclusive = false,
            message = "Refund amount must be greater than zero"
    )
    @Digits(
            integer = 10,
            fraction = 2,
            message = "Refund amount must have at most 10 integer digits and 2 decimal places"
    )
    @Column(
            nullable = false,
            precision = 12,
            scale = 2,
            updatable = false
    )
    private BigDecimal amount;

    @NotNull
    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 3, updatable = false)
    private PaymentCurrency currency;

    @CreationTimestamp
    @Column(name = "initiated_at", nullable = false, updatable = false)
    private LocalDateTime initiatedAt;

    @NotNull
    @Column(name = "status_updated_at", nullable = false)
    private LocalDateTime statusUpdatedAt;

    @Column(name = "completed_at")
    private LocalDateTime completedAt;

    @Column(name = "provider_status_checked_at")
    private LocalDateTime providerStatusCheckedAt;

    @Version
    @Column(nullable = false)
    private Long version;
}
