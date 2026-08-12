package com.driftify.repository;

import com.driftify.model.Car;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.math.BigDecimal;
import java.time.LocalDate;

@Repository
public interface CarSearchRepository extends JpaRepository<Car, Long> {
    @Query(value = """
            SELECT c.*
            FROM cars c
            WHERE c.deleted_at IS NULL
            AND
            (
                :location IS NULL
                OR similarity(LOWER(c.city), LOWER(:location)) > 0.22
                OR similarity(LOWER(c.country), LOWER(:location)) > 0.22
            )
            AND
            (
                CAST(:startDate AS date) IS NULL
                OR CAST(:endDate AS date) IS NULL
                OR NOT EXISTS
                (
                    SELECT 1
                    FROM car_availability ca
                    WHERE ca.car_id = c.id
                    AND ca.unavailable_date >= :startDate
                    AND ca.unavailable_date < :endDate
                )
            )
            AND (:brand IS NULL OR LOWER(c.brand) = LOWER(:brand))
            AND (:model IS NULL
                 OR LOWER(c.model) LIKE LOWER(CONCAT('%', :model, '%')))
            AND (:category IS NULL
                 OR LOWER(c.category) = LOWER(:category))
            AND (:fuelType IS NULL
                 OR c.fuel_type = :fuelType)
            AND (:transmission IS NULL
                 OR c.transmission = :transmission)
            AND (:minSeatingCapacity IS NULL
                 OR c.seating_capacity >= :minSeatingCapacity)
            AND (:minPrice IS NULL
                 OR c.daily_rate >= :minPrice)
            AND (:maxPrice IS NULL
                 OR c.daily_rate <= :maxPrice)
            """,
            countQuery = """
            SELECT COUNT(*)
            FROM cars c
            WHERE c.deleted_at IS NULL
            AND
            (
                :location IS NULL
                OR similarity(LOWER(c.city), LOWER(:location)) > 0.22
                OR similarity(LOWER(c.country), LOWER(:location)) > 0.22
            )
            AND
            (
                CAST(:startDate AS date) IS NULL
                OR CAST(:endDate AS date) IS NULL
                OR NOT EXISTS
                (
                    SELECT 1
                    FROM car_availability ca
                    WHERE ca.car_id = c.id
                    AND ca.unavailable_date >= :startDate
                    AND ca.unavailable_date < :endDate
                )
            )
            AND (:brand IS NULL OR LOWER(c.brand) = LOWER(:brand))
            AND (:model IS NULL
                    OR LOWER(c.model) LIKE LOWER(CONCAT('%', :model, '%')))
            AND (:category IS NULL
                    OR LOWER(c.category) = LOWER(:category))
            AND (:fuelType IS NULL
                    OR c.fuel_type = :fuelType)
            AND (:transmission IS NULL
                    OR c.transmission = :transmission)
            AND (:minSeatingCapacity IS NULL
                    OR c.seating_capacity >= :minSeatingCapacity)
            AND (:minPrice IS NULL
                    OR c.daily_rate >= :minPrice)
            AND (:maxPrice IS NULL
                    OR c.daily_rate <= :maxPrice)
            """,
            nativeQuery = true)
    Page<Car> searchCars(
            @Param("location") String location,
            @Param("startDate") LocalDate startDate,
            @Param("endDate") LocalDate endDate,
            @Param("brand") String brand,
            @Param("model") String model,
            @Param("category") String category,
            @Param("fuelType") String fuelType,
            @Param("transmission") String transmission,
            @Param("minSeatingCapacity") Integer minSeatingCapacity,
            @Param("minPrice") BigDecimal minPrice,
            @Param("maxPrice") BigDecimal maxPrice,
            Pageable pageable);
}
