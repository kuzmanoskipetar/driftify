package com.driftify.validation.validator;

import com.driftify.model.dto.CarSearchRequestDTO;
import jakarta.validation.ConstraintViolation;
import jakarta.validation.Validation;
import jakarta.validation.Validator;
import jakarta.validation.ValidatorFactory;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

class DateRangeValidatorTest {

    private static ValidatorFactory validatorFactory;
    private static Validator validator;

    @BeforeAll
    static void setUpValidator() {
        validatorFactory = Validation.buildDefaultValidatorFactory();
        validator = validatorFactory.getValidator();
    }

    @AfterAll
    static void closeValidatorFactory() {
        validatorFactory.close();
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
                .startDate(LocalDate.now().plusDays(1))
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
                .endDate(LocalDate.now().plusDays(2))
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
                .startDate(LocalDate.now().minusDays(1))
                .endDate(LocalDate.now().plusDays(1))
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
        LocalDate rentalDate = LocalDate.now().plusDays(1);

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
                .startDate(LocalDate.now().plusDays(2))
                .endDate(LocalDate.now().plusDays(1))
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
                .startDate(LocalDate.now().plusDays(1))
                .endDate(LocalDate.now().plusDays(3))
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