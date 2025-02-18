package com.driftify.repository;

import com.driftify.model.CarAvailability;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.time.LocalDate;

@Repository
public interface CarAvailabilityRepository extends JpaRepository<CarAvailability, Long> {
    boolean existsByCarIdAndUnavailableDateBetween(Long carId, LocalDate startDate, LocalDate endDate);

    void deleteByCarIdAndUnavailableDateBetween(Long carId, LocalDate startDate, LocalDate endDate);

    void deleteByUnavailableDateBefore(LocalDate today);
}
