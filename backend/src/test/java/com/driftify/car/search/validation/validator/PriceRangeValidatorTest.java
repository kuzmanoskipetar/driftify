package com.driftify.car.search.validation.validator;

import com.driftify.car.search.dto.CarSearchRequestDTO;
import jakarta.validation.ConstraintViolation;
import jakarta.validation.Validator;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.springframework.context.annotation.AnnotationConfigApplicationContext;
import org.springframework.validation.beanvalidation.LocalValidatorFactoryBean;

import java.math.BigDecimal;
import java.time.Clock;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

class PriceRangeValidatorTest {

    private static AnnotationConfigApplicationContext applicationContext;
    private static LocalValidatorFactoryBean validatorFactory;
    private static Validator validator;

    @BeforeAll
    static void setUpValidator() {
        applicationContext = new AnnotationConfigApplicationContext();
        applicationContext.registerBean(Clock.class, Clock::systemUTC);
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
    void shouldAllowSearchWithoutPriceFilters() {
        CarSearchRequestDTO request = CarSearchRequestDTO.builder()
                .build();

        Set<ConstraintViolation<CarSearchRequestDTO>> violations = validator.validate(request);

        assertTrue(violations.isEmpty());
    }

    @Test
    void shouldAllowOnlyMinimumPrice() {
        CarSearchRequestDTO request = CarSearchRequestDTO.builder()
                .minPrice(new BigDecimal("50.00"))
                .build();

        Set<ConstraintViolation<CarSearchRequestDTO>> violations = validator.validate(request);

        assertTrue(violations.isEmpty());
    }

    @Test
    void shouldAllowOnlyMaximumPrice() {
        CarSearchRequestDTO request = CarSearchRequestDTO.builder()
                .maxPrice(new BigDecimal("150.00"))
                .build();

        Set<ConstraintViolation<CarSearchRequestDTO>> violations = validator.validate(request);

        assertTrue(violations.isEmpty());
    }

    @Test
    void shouldAllowEqualMinimumAndMaximumPrice() {
        CarSearchRequestDTO request = CarSearchRequestDTO.builder()
                .minPrice(new BigDecimal("100.00"))
                .maxPrice(new BigDecimal("100.00"))
                .build();

        Set<ConstraintViolation<CarSearchRequestDTO>> violations = validator.validate(request);

        assertTrue(violations.isEmpty());
    }

    @Test
    void shouldAllowMinimumPriceBelowMaximumPrice() {
        CarSearchRequestDTO request = CarSearchRequestDTO.builder()
                .minPrice(new BigDecimal("50.00"))
                .maxPrice(new BigDecimal("150.00"))
                .build();

        Set<ConstraintViolation<CarSearchRequestDTO>> violations = validator.validate(request);

        assertTrue(violations.isEmpty());
    }

    @Test
    void shouldRejectMinimumPriceAboveMaximumPrice() {
        CarSearchRequestDTO request = CarSearchRequestDTO.builder()
                .minPrice(new BigDecimal("150.00"))
                .maxPrice(new BigDecimal("50.00"))
                .build();

        Set<ConstraintViolation<CarSearchRequestDTO>> violations = validator.validate(request);

        assertEquals(1, violations.size());

        ConstraintViolation<CarSearchRequestDTO> violation = violations.iterator().next();

        assertAll(
                () -> assertEquals(
                        "maxPrice",
                        violation.getPropertyPath().toString()
                ),
                () -> assertEquals(
                        "Minimum price cannot exceed maximum price",
                        violation.getMessage()
                )
        );
    }
}
