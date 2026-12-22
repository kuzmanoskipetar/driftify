package com.driftify.car.availability.service.impl;

import com.driftify.car.availability.exception.InvalidDateRangeException;
import com.driftify.car.availability.repository.CarAvailabilityRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class CarAvailabilityValidationServiceImplTest {

    private static final Long CAR_ID = 10L;

    private static final Instant FIXED_INSTANT = Instant.parse("2026-06-10T10:15:30Z");

    private static final LocalDate FIXED_DATE = LocalDate.of(2026, 6, 10);

    @Mock
    private CarAvailabilityRepository carAvailabilityRepository;

    private CarAvailabilityValidationServiceImpl validationService;

    @BeforeEach
    void setUp() {
        Clock fixedClock = Clock.fixed(
                FIXED_INSTANT,
                ZoneOffset.UTC
        );

        validationService = new CarAvailabilityValidationServiceImpl(carAvailabilityRepository, fixedClock);
    }

    @Test
    void shouldReturnTrueWhenPeriodHasNoUnavailableDate() {
        LocalDate startDate = FIXED_DATE;
        LocalDate endDate = FIXED_DATE.plusDays(3);

        when(carAvailabilityRepository.existsUnavailableDateForCarInPeriod(CAR_ID, startDate, endDate))
                .thenReturn(false);

        boolean available = validationService.isCarAvailable(CAR_ID, startDate, endDate);

        assertTrue(available);

        verify(carAvailabilityRepository).existsUnavailableDateForCarInPeriod(CAR_ID, startDate, endDate);
    }

    @Test
    void shouldReturnFalseWhenPeriodContainsUnavailableDate() {
        LocalDate startDate = FIXED_DATE.plusDays(1);
        LocalDate endDate = FIXED_DATE.plusDays(4);

        when(carAvailabilityRepository.existsUnavailableDateForCarInPeriod(CAR_ID, startDate, endDate))
                .thenReturn(true);

        boolean available = validationService.isCarAvailable(CAR_ID, startDate, endDate);

        assertFalse(available);

        verify(carAvailabilityRepository).existsUnavailableDateForCarInPeriod(CAR_ID, startDate, endDate);
    }

    @Test
    void shouldAllowPeriodStartingToday() {
        LocalDate endDate = FIXED_DATE.plusDays(1);

        when(carAvailabilityRepository.existsUnavailableDateForCarInPeriod(CAR_ID, FIXED_DATE, endDate))
                .thenReturn(false);

        boolean available = validationService.isCarAvailable(CAR_ID, FIXED_DATE, endDate);

        assertTrue(available);
    }

    @Test
    void shouldRejectPeriodStartingInThePast() {
        LocalDate startDate = FIXED_DATE.minusDays(1);
        LocalDate endDate = FIXED_DATE.plusDays(1);

        InvalidDateRangeException exception = assertThrows(
                InvalidDateRangeException.class,
                () -> validationService.isCarAvailable(CAR_ID, startDate, endDate)
        );

        assertEquals(
                "Start date cannot be in the past.",
                exception.getMessage()
        );

        verifyNoInteractions(carAvailabilityRepository);
    }

    @ParameterizedTest
    @MethodSource("missingDateRanges")
    void shouldRejectPeriodWithMissingDate(LocalDate startDate, LocalDate endDate) {
        InvalidDateRangeException exception = assertThrows(
                InvalidDateRangeException.class,
                () -> validationService.isCarAvailable(CAR_ID, startDate, endDate)
        );

        assertEquals(
                "Start date and end date are required.",
                exception.getMessage()
        );

        verifyNoInteractions(carAvailabilityRepository);
    }

    @ParameterizedTest
    @MethodSource("invalidDateOrderRanges")
    void shouldRejectPeriodWhenEndDateIsNotAfterStartDate(LocalDate startDate, LocalDate endDate) {
        InvalidDateRangeException exception = assertThrows(
                InvalidDateRangeException.class,
                () -> validationService.isCarAvailable(CAR_ID, startDate, endDate)
        );

        assertEquals(
                "End date must be after start date.",
                exception.getMessage()
        );

        verifyNoInteractions(carAvailabilityRepository);
    }

    private static Stream<Arguments> missingDateRanges() {
        return Stream.of(
                Arguments.of(null, FIXED_DATE.plusDays(1)),
                Arguments.of(FIXED_DATE, null),
                Arguments.of(null, null)
        );
    }

    private static Stream<Arguments> invalidDateOrderRanges() {
        return Stream.of(
                Arguments.of(FIXED_DATE, FIXED_DATE),
                Arguments.of(FIXED_DATE.plusDays(2), FIXED_DATE.plusDays(1))
        );
    }
}
