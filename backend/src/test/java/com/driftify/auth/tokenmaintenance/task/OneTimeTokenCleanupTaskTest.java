package com.driftify.auth.tokenmaintenance.task;

import com.driftify.auth.tokenmaintenance.service.OneTimeTokenCleanupService;
import com.driftify.auth.tokenmaintenance.service.OneTimeTokenCleanupResult;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class OneTimeTokenCleanupTaskTest {

    @Mock
    private OneTimeTokenCleanupService oneTimeTokenCleanupService;

    @InjectMocks
    private OneTimeTokenCleanupTask oneTimeTokenCleanupTask;

    @Test
    void shouldDelegateScheduledCleanup() {
        when(oneTimeTokenCleanupService.deleteTokensPastRetention())
                .thenReturn(new OneTimeTokenCleanupResult(2, 3));

        oneTimeTokenCleanupTask.deleteTokensPastRetention();

        verify(oneTimeTokenCleanupService).deleteTokensPastRetention();
    }

    @Test
    void shouldKeepSchedulerAliveWhenCleanupFails() {
        when(oneTimeTokenCleanupService.deleteTokensPastRetention())
                .thenThrow(new IllegalStateException("Database unavailable"));

        assertDoesNotThrow(oneTimeTokenCleanupTask::deleteTokensPastRetention);
    }
}
