package com.driftify.rental.task;

import com.driftify.rental.config.RentalNoShowProperties;
import com.driftify.rental.repository.RentalRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.LocalDateTime;

@Slf4j
@Component
@RequiredArgsConstructor
public class RentalNoShowTask {

    private final RentalRepository rentalRepository;
    private final RentalNoShowProperties noShowProperties;
    private final Clock clock;

    @Scheduled(fixedDelayString = "${application.rental.no-show.check-interval}")
    @Transactional
    public void markOverdueRentalsAsNoShow() {
        int noShowRentalCount = rentalRepository.markPaidApprovedRentalsAsNoShow(
                LocalDateTime.now(clock),
                noShowProperties.batchSize()
        );

        if (noShowRentalCount > 0) {
            log.info("Rental no-show processing completed: marked={}", noShowRentalCount);
        } else {
            log.debug("Rental no-show processing completed: no eligible rentals found");
        }
    }
}
