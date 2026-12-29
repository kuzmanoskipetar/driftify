package com.driftify.infrastructure.persistence;

import com.driftify.car.listing.repository.CarRepository;
import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.Test;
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

import static org.junit.jupiter.api.Assertions.*;

@DataJpaTest(showSql = false)
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
@ActiveProfiles("test")
@Testcontainers
class DatabaseSchemaTest {

    @Container
    private static final PostgreSQLContainer<?> POSTGRES =
            new PostgreSQLContainer<>("postgres:16-alpine")
                    .withDatabaseName("driftify_test")
                    .withUsername("test")
                    .withPassword("test");

    @Autowired
    private Flyway flyway;

    @Autowired
    private CarRepository carRepository;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @DynamicPropertySource
    static void configureDatabase(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", POSTGRES::getJdbcUrl);
        registry.add("spring.datasource.username", POSTGRES::getUsername);
        registry.add("spring.datasource.password", POSTGRES::getPassword);
    }

    @Test
    void shouldApplyAllCurrentMigrationsToFreshDatabase() {
        assertNotNull(flyway.info().current());

        assertAll(
                () -> assertEquals("36", flyway.info().current().getVersion().getVersion()),
                () -> assertEquals(0, flyway.info().pending().length)
        );
    }

    @Test
    void shouldRemoveUnusedLegacyTokenStorage() {
        Long tokenTableCount = jdbcTemplate.queryForObject(
                """
                        SELECT COUNT(*)
                        FROM information_schema.tables
                        WHERE table_schema = 'public'
                          AND table_name = 'tokens'
                        """,
                Long.class
        );

        Long tokenSequenceCount = jdbcTemplate.queryForObject(
                """
                        SELECT COUNT(*)
                        FROM information_schema.sequences
                        WHERE sequence_schema = 'public'
                          AND sequence_name = 'tokens_seq'
                        """,
                Long.class
        );

        assertAll(
                () -> assertEquals(0L, tokenTableCount),
                () -> assertEquals(0L, tokenSequenceCount)
        );
    }

    @Test
    void shouldKeepPaymentStatusOnlyOnPayments() {
        Long rentalPaymentStatusColumns = jdbcTemplate.queryForObject(
                """
                        SELECT COUNT(*)
                        FROM information_schema.columns
                        WHERE table_schema = 'public'
                          AND table_name = 'rentals'
                          AND column_name = 'payment_status'
                        """,
                Long.class
        );

        Long paymentStatusColumns = jdbcTemplate.queryForObject(
                """
                        SELECT COUNT(*)
                        FROM information_schema.columns
                        WHERE table_schema = 'public'
                          AND table_name = 'payments'
                          AND column_name = 'status'
                        """,
                Long.class
        );

        assertAll(
                () -> assertEquals(0L, rentalPaymentStatusColumns),
                () -> assertEquals(1L, paymentStatusColumns)
        );
    }

    @Test
    void shouldQueryCarsInFreshMigratedDatabase() {
        assertEquals(0L, carRepository.count());
    }
}
