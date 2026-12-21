package com.driftify.rental.task;

import com.driftify.rental.config.RentalNoShowProperties;
import com.driftify.rental.repository.RentalRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Clock;
import java.time.Duration;
import java.time.LocalDateTime;
import java.time.ZoneOffset;

import static org.mockito.Mockito.verify;

@ExtendWith(MockitoExtension.class)
class RentalNoShowTaskTest {

    private static final LocalDateTime CURRENT_TIME = LocalDateTime.of(2026, 12, 15, 10, 5);

    private static final RentalNoShowProperties NO_SHOW_PROPERTIES =
            new RentalNoShowProperties(Duration.ofMinutes(5), 100);

    @Mock
    private RentalRepository rentalRepository;

    private RentalNoShowTask rentalNoShowTask;

    @BeforeEach
    void setUp() {
        Clock clock = Clock.fixed(
                CURRENT_TIME.toInstant(ZoneOffset.UTC),
                ZoneOffset.UTC
        );

        rentalNoShowTask = new RentalNoShowTask(
                rentalRepository,
                NO_SHOW_PROPERTIES,
                clock
        );
    }

    @Test
    void shouldMarkOneConfiguredBatchOfOverdueRentalsAsNoShow() {
        rentalNoShowTask.markOverdueRentalsAsNoShow();

        verify(rentalRepository).markPaidApprovedRentalsAsNoShow(
                CURRENT_TIME,
                NO_SHOW_PROPERTIES.batchSize()
        );
    }
}
