package com.driftify.review.model;

import com.driftify.rental.model.Rental;
import com.driftify.user.model.User;
import com.driftify.infrastructure.persistence.audit.CreationAuditedEntity;
import jakarta.persistence.*;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Entity
@Table(
        name = "renter_reviews",
        uniqueConstraints = @UniqueConstraint(
                name = "uq_renter_review_rental",
                columnNames = "rental_id"
        )
)
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class RenterReview extends CreationAuditedEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.AUTO)
    private Long id;

    @OneToOne(fetch = FetchType.LAZY)
    @JoinColumn(
            name = "rental_id",
            nullable = false,
            unique = true,
            foreignKey = @ForeignKey(name = "fk_renter_reviews_rental")
    )
    private Rental rental;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(
            name = "reviewer_id",
            nullable = false,
            foreignKey = @ForeignKey(name = "fk_renter_reviews_reviewer")
    )
    private User reviewer;

    @Min(1)
    @Max(5)
    @Column(nullable = false)
    private Integer rating;

    @Column(columnDefinition = "text")
    private String comment;

    public String getReviewerFullName() {
        return reviewer.getFirstName()
                + " "
                + reviewer.getLastName();
    }
}
