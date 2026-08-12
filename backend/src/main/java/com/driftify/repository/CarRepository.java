package com.driftify.repository;

import com.driftify.model.Car;
import jakarta.persistence.LockModeType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.Optional;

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

    Optional<Car> findByIdAndDeletedAtIsNull(Long carId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("""
            SELECT car
            FROM Car car
            WHERE car.id = :carId
              AND car.deletedAt IS NULL
            """)
    Optional<Car> findActiveCarByIdForUpdate(@Param("carId") Long carId);

    Page<Car> findByDeletedAtIsNull(Pageable pageable);

    Page<Car> findByOwnerIdAndDeletedAtIsNull(Long ownerId, Pageable pageable);

    long countByOwnerIdAndDeletedAtIsNull(Long ownerId);
}
