package com.driftify.repository;

import com.driftify.model.RenterReview;
import com.driftify.repository.projection.RatingStats;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface RenterReviewRepository extends JpaRepository<RenterReview, Long> {

    boolean existsByRentalId(Long rentalId);

    @EntityGraph(attributePaths = {"rental.renter", "reviewer"})
    List<RenterReview> findByRentalRenterId(Long renterId);

    @EntityGraph(attributePaths = {"rental.renter", "reviewer"})
    Page<RenterReview> findByRentalRenterId(Long renterId, Pageable pageable);

    @EntityGraph(attributePaths = {"rental.renter", "reviewer"})
    List<RenterReview> findByReviewerId(Long reviewerId);

    @EntityGraph(attributePaths = {"rental.renter", "reviewer"})
    Optional<RenterReview> findByRentalIdAndReviewerId(Long rentalId, Long reviewerId);

    @Query("""
            SELECT AVG(review.rating) AS averageRating, COUNT(review) AS reviewCount
            FROM RenterReview review
            WHERE review.rental.renter.id = :renterId
            """)
    RatingStats findRatingStatsByRenterId(@Param("renterId") Long renterId);
}