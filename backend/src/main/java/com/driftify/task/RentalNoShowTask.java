package com.driftify.task;

import com.driftify.config.RentalNoShowProperties;
import com.driftify.repository.RentalRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.LocalDateTime;

@Component
@RequiredArgsConstructor
public class RentalNoShowTask {

    private final RentalRepository rentalRepository;
    private final RentalNoShowProperties noShowProperties;
    private final Clock clock;

    @Scheduled(fixedDelayString = "${application.rental.no-show.check-interval}")
    @Transactional
    public void markOverdueRentalsAsNoShow() {
        rentalRepository.markPaidApprovedRentalsAsNoShow(LocalDateTime.now(clock), noShowProperties.batchSize());
    }
}