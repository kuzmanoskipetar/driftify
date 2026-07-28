package com.driftify.repository;

import com.driftify.model.CarAvailability;
import com.driftify.model.enumeration.UnavailabilityReason;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.time.LocalDate;

@Repository
public interface CarAvailabilityRepository extends JpaRepository<CarAvailability, Long> {
    boolean existsByCarIdAndUnavailableDateBetween(Long carId, LocalDate startDate, LocalDate endDate);

    boolean existsByCarIdAndUnavailableDateBetweenAndReason(Long carId, LocalDate startDate, LocalDate endDate, UnavailabilityReason reason);

    void deleteByCarIdAndUnavailableDateBetweenAndReason(Long carId, LocalDate startDate, LocalDate endDate, UnavailabilityReason reason);

    void deleteByCarIdAndUnavailableDateBetweenAndReasonNot(Long carId, LocalDate startDate, LocalDate endDate, UnavailabilityReason reason);

    void deleteByUnavailableDateBefore(LocalDate today);
}
