package com.driftify.task;

import com.driftify.repository.CarAvailabilityRepository;
import org.springframework.transaction.annotation.Transactional;
import lombok.AllArgsConstructor;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.LocalDate;

@Component
@AllArgsConstructor
public class CarAvailabilityCleanupTask {
    private final CarAvailabilityRepository carAvailabilityRepository;

    @Scheduled(cron = "0 0 0 * * ?")
    @Transactional
    public void cleanupExpiredRecords() {
        LocalDate today = LocalDate.now();
        carAvailabilityRepository.deleteByUnavailableDateBefore(today);
    }
}
