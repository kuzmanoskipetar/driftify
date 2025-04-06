package com.driftify.repository;

import com.driftify.model.Review;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface ReviewRepository extends JpaRepository<Review, Long> {
    List<Review> findByRental_Car_Id(Long carId);

    boolean existsByRentalIdAndReviewerId(Long id, Long userId);

    Page<Review> findByRental_Car_Id(Long carId, Pageable pageable);

    List<Review> findByReviewerId(Long reviewerId);

    Optional<Review> findByRentalIdAndReviewerId(Long rentalId, Long userId);
}