package com.driftify.auth.refreshtoken.task;

import com.driftify.auth.refreshtoken.service.RefreshTokenCleanupService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Slf4j
@Component
@RequiredArgsConstructor
public class RefreshTokenCleanupTask {

    private final RefreshTokenCleanupService refreshTokenCleanupService;

    @Scheduled(fixedDelayString = "${application.security.refresh-token.cleanup.check-interval}")
    public void deleteExpiredTokensPastRetention() {
        try {
            int deletedTokenCount = refreshTokenCleanupService.deleteExpiredTokensPastRetention();

            if (deletedTokenCount > 0) {
                log.info("Deleted {} expired refresh token(s) past retention", deletedTokenCount);
            } else {
                log.debug("Refresh token cleanup completed: no expired tokens past retention found");
            }
        } catch (RuntimeException exception) {
            log.error("Failed to clean up expired refresh tokens", exception);
        }
    }
}
