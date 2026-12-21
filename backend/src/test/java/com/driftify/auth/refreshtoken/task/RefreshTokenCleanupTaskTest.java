package com.driftify.auth.refreshtoken.task;

import com.driftify.auth.refreshtoken.service.RefreshTokenCleanupService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class RefreshTokenCleanupTaskTest {

    @Mock
    private RefreshTokenCleanupService refreshTokenCleanupService;

    @Test
    void shouldDelegateRefreshTokenCleanup() {
        RefreshTokenCleanupTask cleanupTask = new RefreshTokenCleanupTask(
                refreshTokenCleanupService
        );

        when(refreshTokenCleanupService.deleteExpiredTokensPastRetention())
                .thenReturn(3);

        cleanupTask.deleteExpiredTokensPastRetention();

        verify(refreshTokenCleanupService).deleteExpiredTokensPastRetention();
    }

    @Test
    void shouldKeepSchedulerAliveWhenCleanupFails() {
        RefreshTokenCleanupTask cleanupTask = new RefreshTokenCleanupTask(
                refreshTokenCleanupService
        );

        when(refreshTokenCleanupService.deleteExpiredTokensPastRetention())
                .thenThrow(new IllegalStateException("Database unavailable"));

        assertDoesNotThrow(cleanupTask::deleteExpiredTokensPastRetention);

        verify(refreshTokenCleanupService).deleteExpiredTokensPastRetention();
    }
}
