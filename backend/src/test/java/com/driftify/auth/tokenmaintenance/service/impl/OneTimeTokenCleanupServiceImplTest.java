package com.driftify.auth.tokenmaintenance.service.impl;

import com.driftify.auth.tokenmaintenance.config.OneTimeTokenCleanupProperties;
import com.driftify.auth.email.repository.EmailVerificationTokenRepository;
import com.driftify.auth.passwordreset.repository.PasswordResetTokenRepository;
import com.driftify.auth.tokenmaintenance.service.OneTimeTokenCleanupResult;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Pageable;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertAll;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class OneTimeTokenCleanupServiceImplTest {

    private static final LocalDateTime EXPECTED_CUTOFF = LocalDateTime.of(2026, 11, 14, 14, 0);

    @Mock
    private EmailVerificationTokenRepository emailVerificationTokenRepository;

    @Mock
    private PasswordResetTokenRepository passwordResetTokenRepository;

    private OneTimeTokenCleanupServiceImpl oneTimeTokenCleanupService;

    @BeforeEach
    void setUp() {
        OneTimeTokenCleanupProperties cleanupProperties = new OneTimeTokenCleanupProperties(
                Duration.ofHours(1),
                Duration.ofDays(30),
                500
        );

        Clock clock = Clock.fixed(
                Instant.parse("2026-12-14T14:00:00Z"),
                ZoneOffset.UTC
        );

        oneTimeTokenCleanupService = new OneTimeTokenCleanupServiceImpl(
                emailVerificationTokenRepository,
                passwordResetTokenRepository,
                cleanupProperties,
                clock
        );
    }

    @Test
    void shouldDeleteOldestOneTimeTokensPastRetentionInBoundedBatches() {
        List<Long> emailVerificationTokenIds = List.of(10L, 11L);
        List<Long> passwordResetTokenIds = List.of(20L, 21L, 22L);

        when(emailVerificationTokenRepository.findCleanupCandidateIds(
                any(LocalDateTime.class),
                any(Pageable.class)
        )).thenReturn(emailVerificationTokenIds);
        when(passwordResetTokenRepository.findCleanupCandidateIds(
                any(LocalDateTime.class),
                any(Pageable.class)
        )).thenReturn(passwordResetTokenIds);

        OneTimeTokenCleanupResult result = oneTimeTokenCleanupService.deleteTokensPastRetention();

        ArgumentCaptor<LocalDateTime> cutoffCaptor = ArgumentCaptor.forClass(LocalDateTime.class);
        ArgumentCaptor<Pageable> pageableCaptor = ArgumentCaptor.forClass(Pageable.class);

        verify(emailVerificationTokenRepository).findCleanupCandidateIds(
                cutoffCaptor.capture(),
                pageableCaptor.capture()
        );
        verify(passwordResetTokenRepository).findCleanupCandidateIds(
                eq(EXPECTED_CUTOFF),
                pageableCaptor.capture()
        );

        Pageable emailBatchLimit = pageableCaptor.getAllValues().get(0);
        Pageable passwordBatchLimit = pageableCaptor.getAllValues().get(1);

        assertAll(
                () -> assertEquals(EXPECTED_CUTOFF, cutoffCaptor.getValue()),
                () -> assertEquals(0, emailBatchLimit.getPageNumber()),
                () -> assertEquals(500, emailBatchLimit.getPageSize()),
                () -> assertEquals(0, passwordBatchLimit.getPageNumber()),
                () -> assertEquals(500, passwordBatchLimit.getPageSize()),
                () -> assertEquals(2, result.emailVerificationTokenCount()),
                () -> assertEquals(3, result.passwordResetTokenCount()),
                () -> assertEquals(5, result.totalDeletedTokenCount())
        );

        verify(emailVerificationTokenRepository).deleteAllByIdInBatch(emailVerificationTokenIds);
        verify(passwordResetTokenRepository).deleteAllByIdInBatch(passwordResetTokenIds);
    }

    @Test
    void shouldSkipEachDeleteWhenThatTokenTypeHasNoCandidates() {
        List<Long> passwordResetTokenIds = List.of(20L);

        when(emailVerificationTokenRepository.findCleanupCandidateIds(
                any(LocalDateTime.class),
                any(Pageable.class)
        )).thenReturn(List.of());
        when(passwordResetTokenRepository.findCleanupCandidateIds(
                any(LocalDateTime.class),
                any(Pageable.class)
        )).thenReturn(passwordResetTokenIds);

        OneTimeTokenCleanupResult result = oneTimeTokenCleanupService.deleteTokensPastRetention();

        assertAll(
                () -> assertEquals(0, result.emailVerificationTokenCount()),
                () -> assertEquals(1, result.passwordResetTokenCount()),
                () -> assertEquals(1, result.totalDeletedTokenCount())
        );

        verify(emailVerificationTokenRepository, never()).deleteAllByIdInBatch(any());
        verify(passwordResetTokenRepository).deleteAllByIdInBatch(passwordResetTokenIds);
    }
}
