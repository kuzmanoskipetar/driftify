package com.driftify.car.availability.task;

import com.driftify.car.availability.repository.CarAvailabilityRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.LocalDate;

@Slf4j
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

        long deletedAvailabilityCount = carAvailabilityRepository.deleteByUnavailableDateBefore(today);

        if (deletedAvailabilityCount > 0) {
            log.info("Car availability cleanup completed: deleted={}", deletedAvailabilityCount);
        } else {
            log.debug("Car availability cleanup completed: no obsolete records found");
        }
    }
}
