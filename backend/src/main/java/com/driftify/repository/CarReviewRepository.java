package com.driftify.repository;

import com.driftify.model.CarReview;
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
public interface CarReviewRepository extends JpaRepository<CarReview, Long> {
    @EntityGraph(attributePaths = {"rental.car", "reviewer"})
    List<CarReview> findByRentalCarId(Long carId);

    @EntityGraph(attributePaths = {"rental.car", "reviewer"})
    Page<CarReview> findByRentalCarId(Long carId, Pageable pageable);

    @EntityGraph(attributePaths = {"rental.car", "reviewer"})
    List<CarReview> findByReviewerId(Long reviewerId);

    @EntityGraph(attributePaths = {"rental.car", "reviewer"})
    Optional<CarReview> findByRentalIdAndReviewerId(Long rentalId, Long userId);

    boolean existsByRentalIdAndReviewerId(Long id, Long userId);

    @Query("""
                SELECT AVG(r.rating) AS averageRating, COUNT(r) AS reviewCount
                FROM CarReview r
                WHERE r.rental.car.id = :carId
            """)
    RatingStats findRatingStatsByCarId(@Param("carId") Long carId);

    @Query("""
                 SELECT AVG(r.rating) AS averageRating, COUNT(r) AS reviewCount
                 FROM CarReview r
                 WHERE r.rental.car.owner.id = :ownerId
            """)
    RatingStats findRatingStatsByOwnerId(@Param("ownerId") Long ownerId);
}