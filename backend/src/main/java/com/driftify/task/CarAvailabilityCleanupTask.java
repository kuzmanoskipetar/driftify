package com.driftify.task;

import com.driftify.repository.CarAvailabilityRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.LocalDate;

@Component
@RequiredArgsConstructor
public class CarAvailabilityCleanupTask {

    private final CarAvailabilityRepository carAvailabilityRepository;
    private final Clock clock;

    @Scheduled(
            cron = "0 0 0 * * ?",
            zone = "${application.time.zone}"
    )
    @Transactional
    public void cleanupExpiredRecords() {
        LocalDate today = LocalDate.now(clock);

        carAvailabilityRepository.deleteByUnavailableDateBefore(today);
    }
}
