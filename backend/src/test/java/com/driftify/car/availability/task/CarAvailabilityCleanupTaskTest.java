package com.driftify.car.availability.task;

import com.driftify.car.availability.repository.CarAvailabilityRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;

import static org.mockito.Mockito.verify;

@ExtendWith(MockitoExtension.class)
class CarAvailabilityCleanupTaskTest {

    private static final Clock FIXED_CLOCK = Clock.fixed(
            Instant.parse("2026-09-29T10:15:30Z"),
            ZoneId.of("Europe/Skopje")
    );

    @Mock
    private CarAvailabilityRepository carAvailabilityRepository;

    private CarAvailabilityCleanupTask carAvailabilityCleanupTask;

    @BeforeEach
    void setUp() {
        carAvailabilityCleanupTask = new CarAvailabilityCleanupTask(
                carAvailabilityRepository,
                FIXED_CLOCK
        );
    }

    @Test
    void shouldDeleteAvailabilityRecordsBeforeToday() {
        carAvailabilityCleanupTask.cleanupExpiredRecords();

        verify(carAvailabilityRepository).deleteByUnavailableDateBefore(
                LocalDate.of(2026, 9, 29)
        );
    }
}
