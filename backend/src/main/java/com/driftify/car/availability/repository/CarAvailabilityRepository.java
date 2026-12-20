package com.driftify.car.availability.repository;

import com.driftify.car.availability.model.CarAvailability;
import com.driftify.car.availability.model.enumeration.UnavailabilityReason;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDate;

@Repository
public interface CarAvailabilityRepository extends JpaRepository<CarAvailability, Long> {
    @Query("""
            SELECT EXISTS (
                SELECT 1
                FROM CarAvailability availability
                WHERE availability.car.id = :carId
                  AND availability.unavailableDate >= :startDateInclusive
                  AND availability.unavailableDate < :endDateExclusive
            )
            """)
    boolean existsUnavailableDateForCarInPeriod(
            @Param("carId") Long carId,
            @Param("startDateInclusive") LocalDate startDateInclusive,
            @Param("endDateExclusive") LocalDate endDateExclusive
    );

    @Query("""
            SELECT EXISTS (
                SELECT 1
                FROM CarAvailability availability
                WHERE availability.car.id = :carId
                  AND availability.unavailableDate >= :startDateInclusive
                  AND availability.unavailableDate < :endDateExclusive
                  AND availability.reason = :reason
            )
            """)
    boolean existsUnavailableDateForCarInPeriodWithReason(
            @Param("carId") Long carId,
            @Param("startDateInclusive") LocalDate startDateInclusive,
            @Param("endDateExclusive") LocalDate endDateExclusive,
            @Param("reason") UnavailabilityReason reason
    );

    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("""
            DELETE FROM CarAvailability availability
            WHERE availability.car.id = :carId
              AND availability.unavailableDate >= :startDateInclusive
              AND availability.unavailableDate < :endDateExclusive
              AND availability.reason = :reason
            """)
    void deleteUnavailableDatesForCarInPeriodWithReason(
            @Param("carId") Long carId,
            @Param("startDateInclusive") LocalDate startDateInclusive,
            @Param("endDateExclusive") LocalDate endDateExclusive,
            @Param("reason") UnavailabilityReason reason
    );

    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("""
            DELETE FROM CarAvailability availability
            WHERE availability.car.id = :carId
              AND availability.unavailableDate >= :startDateInclusive
              AND availability.unavailableDate < :endDateExclusive
              AND availability.reason <> :excludedReason
            """)
    void deleteUnavailableDatesForCarInPeriodExcludingReason(
            @Param("carId") Long carId,
            @Param("startDateInclusive") LocalDate startDateInclusive,
            @Param("endDateExclusive") LocalDate endDateExclusive,
            @Param("excludedReason") UnavailabilityReason excludedReason
    );

    long deleteByUnavailableDateBefore(LocalDate today);
}
