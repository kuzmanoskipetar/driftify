package com.driftify.repository;

import com.driftify.model.Car;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

@Repository
public interface CarRepository extends JpaRepository<Car, Long> {

    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("""
            UPDATE Car c
            SET c.averageRating = :averageRating,
                c.reviewCount = :reviewCount
            WHERE c.id = :carId
            """)
    void updateRatingStats(@Param("carId") Long carId, @Param("averageRating") Double averageRating, @Param("reviewCount") Long reviewCount);

    long countByOwnerId(Long ownerId);

    Page<Car> findByOwnerId(Long ownerId, Pageable pageable);
}
