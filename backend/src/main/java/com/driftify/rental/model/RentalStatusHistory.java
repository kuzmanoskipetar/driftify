package com.driftify.rental.model;

import com.driftify.user.model.User;
import com.driftify.rental.model.enumeration.RentalCancellationReason;
import com.driftify.rental.model.enumeration.RentalStatus;
import com.driftify.rental.model.enumeration.RentalTransitionActorType;
import jakarta.persistence.*;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.*;

import java.time.LocalDateTime;

@Entity
@Table(name = "rental_status_history")
@NoArgsConstructor
@AllArgsConstructor
@Getter
@Setter
@Builder
public class RentalStatusHistory {

    @Id
    @GeneratedValue(
            strategy = GenerationType.SEQUENCE,
            generator = "rental_status_history_generator"
    )
    @SequenceGenerator(
            name = "rental_status_history_generator",
            sequenceName = "rental_status_history_seq"
    )
    private Long id;

    @NotNull
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(
            name = "rental_id",
            nullable = false,
            updatable = false,
            foreignKey = @ForeignKey(name = "fk_rental_status_history_rental")
    )
    private Rental rental;

    @Enumerated(EnumType.STRING)
    @Column(name = "old_status", updatable = false)
    private RentalStatus oldStatus;

    @NotNull
    @Enumerated(EnumType.STRING)
    @Column(name = "new_status", nullable = false, updatable = false)
    private RentalStatus newStatus;

    @NotNull
    @Enumerated(EnumType.STRING)
    @Column(name = "actor_type", nullable = false, updatable = false)
    private RentalTransitionActorType actorType;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(
            name = "actor_user_id",
            updatable = false,
            foreignKey = @ForeignKey(name = "fk_rental_status_history_actor_user")
    )
    private User actorUser;

    @Enumerated(EnumType.STRING)
    @Column(name = "cancellation_reason", updatable = false)
    private RentalCancellationReason cancellationReason;

    @Size(max = 500)
    @Column(name = "cancellation_details", length = 500, updatable = false)
    private String cancellationDetails;

    @NotNull
    @Column(name = "transitioned_at", nullable = false, updatable = false)
    private LocalDateTime transitionedAt;
}
