package com.driftify.review.model;

import com.driftify.rental.model.Rental;
import com.driftify.user.model.User;
import com.driftify.infrastructure.persistence.audit.CreationAuditedEntity;
import jakarta.persistence.*;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import lombok.*;

@Entity
@Table(
        name = "car_reviews",
        uniqueConstraints = @UniqueConstraint(
                name = "uq_car_review_rental",
                columnNames = "rental_id"
        )
)
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class CarReview extends CreationAuditedEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.AUTO)
    private Long id;

    @OneToOne(fetch = FetchType.LAZY)
    @JoinColumn(
            name = "rental_id",
            nullable = false,
            foreignKey = @ForeignKey(name = "fk_car_reviews_rental")
    )
    private Rental rental;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(
            name = "reviewer_id",
            nullable = false,
            foreignKey = @ForeignKey(name = "fk_car_reviews_reviewer")
    )
    private User reviewer;

    @Min(1)
    @Max(5)
    @Column(nullable = false)
    private Integer rating;

    @Column(columnDefinition = "text")
    private String comment;

    public String getReviewerFullName() {
        return reviewer.getFirstName() + " " + reviewer.getLastName();
    }
}
