package com.driftify.repository;

import com.driftify.model.Car;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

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
    Page<Car> searchByLocationAndDates(
            @Param("location") String location,
            @Param("startDate") LocalDate startDate,
            @Param("endDate") LocalDate endDate,
            Pageable pageable);
}
