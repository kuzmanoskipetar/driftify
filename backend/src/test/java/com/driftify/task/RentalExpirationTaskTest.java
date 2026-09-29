package com.driftify.task;

import com.driftify.model.enumeration.RentalStatus;
import com.driftify.repository.RentalRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;

import static org.mockito.Mockito.verify;

@ExtendWith(MockitoExtension.class)
class RentalExpirationTaskTest {

    private static final Clock FIXED_CLOCK = Clock.fixed(
            Instant.parse("2026-09-29T10:15:30Z"),
            ZoneId.of("Europe/Skopje")
    );

    @Mock
    private RentalRepository rentalRepository;

    private RentalExpirationTask rentalExpirationTask;

    @BeforeEach
    void setUp() {
        rentalExpirationTask = new RentalExpirationTask(
                rentalRepository,
                FIXED_CLOCK
        );
    }

    @Test
    void shouldExpirePendingRentalsStartingBeforeToday() {
        rentalExpirationTask.expireStalePendingRentals();

        verify(rentalRepository).expirePendingRentalsStartingBefore(
                LocalDate.of(2026, 9, 29),
                RentalStatus.PENDING,
                RentalStatus.EXPIRED,
                LocalDateTime.of(
                        2026,
                        9,
                        29,
                        12,
                        15,
                        30
                )
        );
    }
}