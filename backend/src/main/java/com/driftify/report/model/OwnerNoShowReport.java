package com.driftify.report.model;

import com.driftify.rental.model.Rental;
import com.driftify.user.model.User;
import com.driftify.report.model.enumeration.OwnerNoShowReportStatus;
import jakarta.persistence.*;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.*;

import java.time.LocalDateTime;

@Entity
@Table(
        name = "owner_no_show_reports",
        uniqueConstraints = @UniqueConstraint(
                name = "uq_owner_no_show_reports_rental",
                columnNames = "rental_id"
        )
)
@NoArgsConstructor
@AllArgsConstructor
@Getter
@Setter
@Builder
public class OwnerNoShowReport {

    @Id
    @GeneratedValue(
            strategy = GenerationType.SEQUENCE,
            generator = "owner_no_show_reports_generator"
    )
    @SequenceGenerator(
            name = "owner_no_show_reports_generator",
            sequenceName = "owner_no_show_reports_seq"
    )
    private Long id;

    @NotNull
    @OneToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(
            name = "rental_id",
            nullable = false,
            updatable = false,
            foreignKey = @ForeignKey(name = "fk_owner_no_show_reports_rental")
    )
    private Rental rental;

    @NotNull
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(
            name = "reporter_id",
            nullable = false,
            updatable = false,
            foreignKey = @ForeignKey(name = "fk_owner_no_show_reports_reporter")
    )
    private User reporter;

    @NotNull
    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 50)
    private OwnerNoShowReportStatus status;

    @NotNull
    @Size(max = 500)
    @Column(nullable = false, length = 500, updatable = false)
    private String details;

    @NotNull
    @Column(name = "reported_at", nullable = false, updatable = false)
    private LocalDateTime reportedAt;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(
            name = "resolved_by_id",
            foreignKey = @ForeignKey(name = "fk_owner_no_show_reports_resolver")
    )
    private User resolvedBy;

    @Size(max = 500)
    @Column(name = "resolution_details", length = 500)
    private String resolutionDetails;

    @Column(name = "resolved_at")
    private LocalDateTime resolvedAt;

    @Version
    @Column(nullable = false)
    private Long version;
}
