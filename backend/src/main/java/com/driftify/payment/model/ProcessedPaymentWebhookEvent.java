package com.driftify.payment.model;

import com.driftify.payment.model.enumeration.PaymentProvider;
import jakarta.persistence.*;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.*;

import java.time.Instant;

@Entity
@Table(
        name = "processed_payment_webhook_events",
        uniqueConstraints = {
                @UniqueConstraint(
                        name = "uq_processed_payment_webhook_events_provider_event",
                        columnNames = {"provider", "provider_event_id"}
                )
        }
)
@NoArgsConstructor
@AllArgsConstructor
@Getter
@Setter
@Builder
public class ProcessedPaymentWebhookEvent {

    @Id
    @GeneratedValue(
            strategy = GenerationType.SEQUENCE,
            generator = "processed_payment_webhook_events_generator"
    )
    @SequenceGenerator(
            name = "processed_payment_webhook_events_generator",
            sequenceName = "processed_payment_webhook_events_seq"
    )
    private Long id;

    @NotNull
    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 50, updatable = false)
    private PaymentProvider provider;

    @NotBlank
    @Size(max = 255)
    @Column(name = "provider_event_id", nullable = false, updatable = false)
    private String providerEventId;

    @NotNull
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(
            name = "payment_id",
            nullable = false,
            updatable = false,
            foreignKey = @ForeignKey(name = "fk_processed_payment_webhook_events_payment")
    )
    private Payment payment;

    @NotNull
    @Column(name = "processed_at", nullable = false, updatable = false)
    private Instant processedAt;
}