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
        SELECT DISTINCT c.* FROM cars c
        LEFT JOIN car_availability ca ON c.id = ca.car_id
        WHERE
            (COALESCE(:location, '') = '' OR
             similarity(LOWER(c.city), LOWER(COALESCE(:location, ''))) > 0.3 OR
             similarity(LOWER(c.country), LOWER(COALESCE(:location, ''))) > 0.3)
        AND
            (CAST(:startDate AS DATE) IS NULL AND CAST(:endDate AS DATE) IS NULL OR
             NOT EXISTS (
                 SELECT 1 FROM car_availability ca2
                 WHERE ca2.car_id = c.id
                 AND ca2.unavailable_date BETWEEN CAST(:startDate AS DATE) AND CAST(:endDate AS DATE)
             ))""",
            countQuery = """
            SELECT COUNT(DISTINCT c.id) FROM cars c
            LEFT JOIN car_availability ca ON c.id = ca.car_id
            WHERE
                (COALESCE(:location, '') = '' OR
                 similarity(LOWER(c.city), LOWER(COALESCE(:location, ''))) > 0.3 OR
                 similarity(LOWER(c.country), LOWER(COALESCE(:location, ''))) > 0.3)
            AND
                (CAST(:startDate AS DATE) IS NULL AND CAST(:endDate AS DATE) IS NULL OR
                 NOT EXISTS (
                     SELECT 1 FROM car_availability ca2
                     WHERE ca2.car_id = c.id
                     AND ca2.unavailable_date BETWEEN CAST(:startDate AS DATE) AND CAST(:endDate AS DATE)
                 ))""",
            nativeQuery = true)
    Page<Car> basicSearch(
            @Param("location") String location,
            @Param("startDate") LocalDate startDate,
            @Param("endDate") LocalDate endDate,
            Pageable pageable);

    @Query(value = """
        SELECT DISTINCT c.* FROM cars c
        LEFT JOIN car_availability ca ON c.id = ca.car_id
        WHERE
            (COALESCE(:location, '') = '' OR
             similarity(LOWER(c.city), LOWER(COALESCE(:location, ''))) > 0.3 OR
             similarity(LOWER(c.country), LOWER(COALESCE(:location, ''))) > 0.3)
        AND
            (CAST(:startDate AS DATE) IS NULL AND CAST(:endDate AS DATE) IS NULL OR
             NOT EXISTS (
                 SELECT 1 FROM car_availability ca2
                 WHERE ca2.car_id = c.id
                 AND ca2.unavailable_date BETWEEN CAST(:startDate AS DATE) AND CAST(:endDate AS DATE)
             ))
        AND
            (COALESCE(:brand, '') = '' OR LOWER(c.brand) = LOWER(:brand))
        AND
            (COALESCE(:model, '') = '' OR LOWER(c.model) LIKE LOWER(CONCAT('%', :model, '%')))
        AND
            (COALESCE(:category, '') = '' OR LOWER(c.category) = LOWER(:category))
        AND
            (COALESCE(:fuelType, '') = '' OR LOWER(c.fuel_type) = LOWER(:fuelType))
        AND
            (COALESCE(:transmission, '') = '' OR LOWER(c.transmission) = LOWER(:transmission))
        AND
            (:minSeatingCapacity IS NULL OR c.seating_capacity >= :minSeatingCapacity)
        AND
            (:minPrice IS NULL OR c.daily_rate >= :minPrice)
        AND
            (:maxPrice IS NULL OR c.daily_rate <= :maxPrice)
        """,
            countQuery = """
        SELECT COUNT(DISTINCT c.id) FROM cars c
        LEFT JOIN car_availability ca ON c.id = ca.car_id
        WHERE
                (COALESCE(:location, '') = '' OR
             similarity(LOWER(c.city), LOWER(COALESCE(:location, ''))) > 0.3 OR
             similarity(LOWER(c.country), LOWER(COALESCE(:location, ''))) > 0.3)
        AND
            (CAST(:startDate AS DATE) IS NULL AND CAST(:endDate AS DATE) IS NULL OR
             NOT EXISTS (
                 SELECT 1 FROM car_availability ca2
                 WHERE ca2.car_id = c.id
                 AND ca2.unavailable_date BETWEEN CAST(:startDate AS DATE) AND CAST(:endDate AS DATE)
             ))
        AND
            (COALESCE(:brand, '') = '' OR LOWER(c.brand) = LOWER(:brand))
        AND
            (COALESCE(:model, '') = '' OR LOWER(c.model) LIKE LOWER(CONCAT('%', :model, '%')))
        AND
            (COALESCE(:category, '') = '' OR LOWER(c.category) = LOWER(:category))
        AND
            (COALESCE(:fuelType, '') = '' OR LOWER(c.fuel_type) = LOWER(:fuelType))
        AND
            (COALESCE(:transmission, '') = '' OR LOWER(c.transmission) = LOWER(:transmission))
        AND
            (:minSeatingCapacity IS NULL OR c.seating_capacity >= :minSeatingCapacity)
        AND
            (:minPrice IS NULL OR c.daily_rate >= :minPrice)
        AND
            (:maxPrice IS NULL OR c.daily_rate <= :maxPrice)
        """,
            nativeQuery = true)
    Page<Car> advancedFilteredSearch(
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
