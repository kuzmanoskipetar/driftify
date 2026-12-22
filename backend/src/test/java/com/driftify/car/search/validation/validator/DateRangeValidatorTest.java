package com.driftify.car.search.validation.validator;

import com.driftify.car.search.dto.CarSearchRequestDTO;
import jakarta.validation.ConstraintViolation;
import jakarta.validation.Validator;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.springframework.context.annotation.AnnotationConfigApplicationContext;
import org.springframework.validation.beanvalidation.LocalValidatorFactoryBean;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

class DateRangeValidatorTest {

    private static final ZoneId BUSINESS_ZONE = ZoneId.of("Europe/Skopje");
    private static final LocalDate TODAY = LocalDate.of(2026, 9, 29);

    private static AnnotationConfigApplicationContext applicationContext;
    private static LocalValidatorFactoryBean validatorFactory;
    private static Validator validator;

    @BeforeAll
    static void setUpValidator() {
        Clock clock = Clock.fixed(
                Instant.parse("2026-09-29T10:15:30Z"),
                BUSINESS_ZONE
        );

        applicationContext = new AnnotationConfigApplicationContext();
        applicationContext.registerBean(Clock.class, () -> clock);
        applicationContext.refresh();

        validatorFactory = new LocalValidatorFactoryBean();
        validatorFactory.setApplicationContext(applicationContext);
        validatorFactory.afterPropertiesSet();
        validator = validatorFactory;
    }

    @AfterAll
    static void closeValidatorFactory() {
        validatorFactory.close();
        applicationContext.close();
    }

    @Test
    void shouldAllowSearchWithoutDateFilters() {
        CarSearchRequestDTO request = CarSearchRequestDTO.builder()
                .build();

        Set<ConstraintViolation<CarSearchRequestDTO>> violations = validator.validate(request);

        assertTrue(violations.isEmpty());
    }

    @Test
    void shouldRequireEndDateWhenStartDateIsProvided() {
        CarSearchRequestDTO request = CarSearchRequestDTO.builder()
                .startDate(TODAY.plusDays(1))
                .build();

        ConstraintViolation<CarSearchRequestDTO> violation = assertSingleViolation(request);

        assertAll(
                () -> assertEquals(
                        "endDate",
                        violation.getPropertyPath().toString()
                ),
                () -> assertEquals(
                        "Start date and end date must be provided together.",
                        violation.getMessage()
                )
        );
    }

    @Test
    void shouldRequireStartDateWhenEndDateIsProvided() {
        CarSearchRequestDTO request = CarSearchRequestDTO.builder()
                .endDate(TODAY.plusDays(2))
                .build();

        ConstraintViolation<CarSearchRequestDTO> violation = assertSingleViolation(request);

        assertAll(
                () -> assertEquals(
                        "startDate",
                        violation.getPropertyPath().toString()
                ),
                () -> assertEquals(
                        "Start date and end date must be provided together.",
                        violation.getMessage()
                )
        );
    }

    @Test
    void shouldRejectStartDateInThePast() {
        CarSearchRequestDTO request = CarSearchRequestDTO.builder()
                .startDate(TODAY.minusDays(1))
                .endDate(TODAY.plusDays(1))
                .build();

        ConstraintViolation<CarSearchRequestDTO> violation = assertSingleViolation(request);

        assertAll(
                () -> assertEquals(
                        "startDate",
                        violation.getPropertyPath().toString()
                ),
                () -> assertEquals(
                        "Start date cannot be in the past.",
                        violation.getMessage()
                )
        );
    }

    @Test
    void shouldRejectSameStartAndEndDate() {
        LocalDate rentalDate = TODAY.plusDays(1);

        CarSearchRequestDTO request = CarSearchRequestDTO.builder()
                .startDate(rentalDate)
                .endDate(rentalDate)
                .build();

        ConstraintViolation<CarSearchRequestDTO> violation = assertSingleViolation(request);

        assertAll(
                () -> assertEquals(
                        "endDate",
                        violation.getPropertyPath().toString()
                ),
                () -> assertEquals(
                        "End date must be after start date.",
                        violation.getMessage()
                )
        );
    }

    @Test
    void shouldRejectEndDateBeforeStartDate() {
        CarSearchRequestDTO request = CarSearchRequestDTO.builder()
                .startDate(TODAY.plusDays(2))
                .endDate(TODAY.plusDays(1))
                .build();

        ConstraintViolation<CarSearchRequestDTO> violation = assertSingleViolation(request);

        assertAll(
                () -> assertEquals(
                        "endDate",
                        violation.getPropertyPath().toString()
                ),
                () -> assertEquals(
                        "End date must be after start date.",
                        violation.getMessage()
                )
        );
    }

    @Test
    void shouldAllowValidFutureDateRange() {
        CarSearchRequestDTO request = CarSearchRequestDTO.builder()
                .startDate(TODAY.plusDays(1))
                .endDate(TODAY.plusDays(3))
                .build();

        Set<ConstraintViolation<CarSearchRequestDTO>> violations = validator.validate(request);

        assertTrue(violations.isEmpty());
    }

    private ConstraintViolation<CarSearchRequestDTO> assertSingleViolation(CarSearchRequestDTO request) {
        Set<ConstraintViolation<CarSearchRequestDTO>> violations = validator.validate(request);

        assertEquals(1, violations.size());

        return violations.iterator().next();
    }
}
