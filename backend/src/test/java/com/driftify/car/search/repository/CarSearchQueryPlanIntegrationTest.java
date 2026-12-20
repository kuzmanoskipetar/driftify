package com.driftify.car.search.repository;

import lombok.extern.slf4j.Slf4j;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.jdbc.AutoConfigureTestDatabase;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertAll;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

@Slf4j
@DataJpaTest(showSql = false)
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
@ActiveProfiles("test")
@Testcontainers
@EnabledIfEnvironmentVariable(named = "RUN_QUERY_PLAN_TESTS", matches = "true")
class CarSearchQueryPlanIntegrationTest {

    private static final int SEARCH_FIXTURE_SIZE = 10_000;

    @Container
    private static final PostgreSQLContainer<?> POSTGRES =
            new PostgreSQLContainer<>("postgres:16-alpine")
                    .withDatabaseName("driftify_test")
                    .withUsername("test")
                    .withPassword("test");

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @DynamicPropertySource
    static void configureDatabase(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", POSTGRES::getJdbcUrl);
        registry.add("spring.datasource.username", POSTGRES::getUsername);
        registry.add("spring.datasource.password", POSTGRES::getPassword);
    }

    @Test
    void shouldMeasureRepresentativeCarSearchQueryPlans() {
        createSearchFixture();

        String fuzzyLocationPlan = explain("""
                SELECT COUNT(*)
                FROM cars car
                WHERE car.deleted_at IS NULL
                  AND (
                      car.city % 'Munih'
                      OR car.country % 'Munih'
                  )
                """);

        String availabilityPlan = explain("""
                SELECT COUNT(*)
                FROM cars car
                WHERE car.deleted_at IS NULL
                  AND NOT EXISTS (
                      SELECT 1
                      FROM car_availability availability
                      WHERE availability.car_id = car.id
                        AND availability.unavailable_date >= DATE '2027-06-10'
                        AND availability.unavailable_date < DATE '2027-06-15'
                  )
                """);

        log.info("Fuzzy location search plan:{}{}", System.lineSeparator(), fuzzyLocationPlan);
        log.info("Availability search plan:{}{}", System.lineSeparator(), availabilityPlan);

        assertAll(
                () -> assertFalse(fuzzyLocationPlan.isBlank()),
                () -> assertTrue(fuzzyLocationPlan.contains("cars")),
                () -> assertTrue(fuzzyLocationPlan.contains("trgm_idx_city")),
                () -> assertTrue(fuzzyLocationPlan.contains("trgm_idx_country")),
                () -> assertFalse(availabilityPlan.isBlank()),
                () -> assertTrue(availabilityPlan.contains("car_availability"))
        );
    }

    private void createSearchFixture() {
        Long ownerId = jdbcTemplate.queryForObject("""
                INSERT INTO users (
                    id,
                    created_at,
                    email,
                    first_name,
                    is_email_verified,
                    last_name,
                    password,
                    username
                )
                VALUES (
                    nextval('users_seq'),
                    CURRENT_TIMESTAMP,
                    'query-plan-owner@driftify.test',
                    'Query',
                    TRUE,
                    'Plan',
                    'encoded-password',
                    'query_plan_owner'
                )
                RETURNING id
                """, Long.class);

        jdbcTemplate.update("""
                INSERT INTO cars (
                    id,
                    additional_features,
                    brand,
                    category,
                    created_at,
                    daily_rate,
                    first_registration,
                    fuel_consumption,
                    fuel_type,
                    mileage,
                    model,
                    number_of_doors,
                    seating_capacity,
                    transmission,
                    user_id,
                    city,
                    country
                )
                SELECT nextval('cars_seq'),
                       '{}'::jsonb,
                       CASE WHEN fixture_number % 20 = 0 THEN 'BMW' ELSE 'Toyota' END,
                       CASE WHEN fixture_number % 3 = 0 THEN 'SUV' ELSE 'Sedan' END,
                       CURRENT_TIMESTAMP,
                       30 + fixture_number % 170,
                       DATE '2020-01-01',
                       6.0,
                       CASE WHEN fixture_number % 2 = 0 THEN 'DIESEL' ELSE 'PETROL' END,
                       10000 + fixture_number,
                       CASE WHEN fixture_number % 20 = 0 THEN 'X5' ELSE 'Corolla' END,
                       4,
                       5,
                       CASE WHEN fixture_number % 2 = 0 THEN 'AUTOMATIC' ELSE 'MANUAL' END,
                       ?,
                       CASE WHEN fixture_number % 100 = 0 THEN 'Munich' ELSE 'Berlin' END,
                       'Germany'
                FROM generate_series(1, ?) AS fixture_number
                """, ownerId, SEARCH_FIXTURE_SIZE);

        jdbcTemplate.update("""
                WITH ranked_cars AS (
                    SELECT car.id,
                           ROW_NUMBER() OVER (ORDER BY car.id) AS row_number
                    FROM cars car
                    WHERE car.user_id = ?
                )
                INSERT INTO car_availability (
                    id,
                    created_at,
                    reason,
                    unavailable_date,
                    car_id
                )
                SELECT nextval('car_availability_seq'),
                       CURRENT_TIMESTAMP,
                       'MAINTENANCE',
                       DATE '2027-06-12',
                       ranked_car.id
                FROM ranked_cars ranked_car
                WHERE MOD(ranked_car.row_number, 10) = 0
                """, ownerId);

        jdbcTemplate.queryForObject(
                "SELECT gin_clean_pending_list('trgm_idx_city')",
                Long.class
        );
        jdbcTemplate.queryForObject(
                "SELECT gin_clean_pending_list('trgm_idx_country')",
                Long.class
        );

        jdbcTemplate.execute("ANALYZE cars");
        jdbcTemplate.execute("ANALYZE car_availability");
    }

    private String explain(String query) {
        List<String> planLines = jdbcTemplate.queryForList(
                "EXPLAIN (ANALYZE, BUFFERS, FORMAT TEXT) " + query,
                String.class
        );

        return String.join(System.lineSeparator(), planLines);
    }
}
