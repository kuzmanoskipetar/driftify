package com.driftify.auth.tokenmaintenance.task;

import com.driftify.auth.tokenmaintenance.service.OneTimeTokenCleanupService;
import com.driftify.auth.tokenmaintenance.service.OneTimeTokenCleanupResult;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Slf4j
@Component
@RequiredArgsConstructor
public class OneTimeTokenCleanupTask {

    private final OneTimeTokenCleanupService oneTimeTokenCleanupService;

    @Scheduled(fixedDelayString = "${application.security.one-time-token.cleanup.check-interval}")
    public void deleteTokensPastRetention() {
        try {
            OneTimeTokenCleanupResult result = oneTimeTokenCleanupService.deleteTokensPastRetention();

            if (result.totalDeletedTokenCount() > 0) {
                log.info(
                        "Deleted {} email verification and {} password reset token(s) past retention",
                        result.emailVerificationTokenCount(),
                        result.passwordResetTokenCount()
                );
            } else {
                log.debug("One-time security token cleanup completed: no tokens past retention found");
            }
        } catch (RuntimeException exception) {
            log.error("Failed to clean up one-time security tokens", exception);
        }
    }
}
