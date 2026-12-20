package com.driftify.rental.task;

import com.driftify.rental.repository.RentalRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;

@Slf4j
@Component
@RequiredArgsConstructor
public class RentalExpirationTask {

    private final RentalRepository rentalRepository;
    private final Clock clock;

    @Scheduled(
            cron = "0 0 0 * * ?",
            zone = "${application.time.zone}"
    )
    @Transactional
    public void expireStalePendingRentals() {
        LocalDate today = LocalDate.now(clock);

        int expiredRentalCount = rentalRepository.expirePendingRentalsStartingBefore(
                today,
                LocalDateTime.now(clock)
        );

        if (expiredRentalCount > 0) {
            log.info("Rental expiration completed: expired={}", expiredRentalCount);
        } else {
            log.debug("Rental expiration completed: no eligible rentals found");
        }
    }
}
