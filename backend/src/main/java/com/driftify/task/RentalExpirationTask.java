package com.driftify.task;

import com.driftify.model.enumeration.RentalStatus;
import com.driftify.repository.RentalRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;

@Component
@RequiredArgsConstructor
public class RentalExpirationTask {

    private final RentalRepository rentalRepository;
    private final Clock clock;

    @Scheduled(cron = "0 0 0 * * ?")
    @Transactional
    public void expireStalePendingRentals() {
        LocalDate today = LocalDate.now(clock);

        rentalRepository.expirePendingRentalsStartingBefore(
                today,
                RentalStatus.PENDING,
                RentalStatus.EXPIRED,
                LocalDateTime.now(clock)
        );

    }
}