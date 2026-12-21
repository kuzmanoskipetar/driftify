package com.driftify.auth.refreshtoken.service.impl;

import com.driftify.auth.refreshtoken.config.RefreshTokenCleanupProperties;
import com.driftify.auth.refreshtoken.repository.RefreshTokenRepository;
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
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class RefreshTokenCleanupServiceImplTest {

    private static final LocalDateTime EXPECTED_CUTOFF = LocalDateTime.of(2026, 11, 2, 12, 0);

    @Mock
    private RefreshTokenRepository refreshTokenRepository;

    private RefreshTokenCleanupServiceImpl refreshTokenCleanupService;

    @BeforeEach
    void setUp() {
        RefreshTokenCleanupProperties cleanupProperties = new RefreshTokenCleanupProperties(
                Duration.ofHours(1),
                Duration.ofDays(30),
                500
        );

        Clock clock = Clock.fixed(
                Instant.parse("2026-12-02T12:00:00Z"),
                ZoneOffset.UTC
        );

        refreshTokenCleanupService = new RefreshTokenCleanupServiceImpl(
                refreshTokenRepository,
                cleanupProperties,
                clock
        );
    }

    @Test
    void shouldDeleteOldestExpiredTokensPastRetentionInBoundedBatch() {
        List<Long> candidateIds = List.of(10L, 11L, 12L);

        when(refreshTokenRepository.findCleanupCandidateIds(
                any(LocalDateTime.class),
                any(Pageable.class)
        )).thenReturn(candidateIds);

        int deletedTokenCount = refreshTokenCleanupService.deleteExpiredTokensPastRetention();

        ArgumentCaptor<LocalDateTime> cutoffCaptor = ArgumentCaptor.forClass(LocalDateTime.class);
        ArgumentCaptor<Pageable> pageableCaptor = ArgumentCaptor.forClass(Pageable.class);

        verify(refreshTokenRepository).findCleanupCandidateIds(
                cutoffCaptor.capture(),
                pageableCaptor.capture()
        );

        Pageable batchLimit = pageableCaptor.getValue();

        assertAll(
                () -> assertEquals(3, deletedTokenCount),
                () -> assertEquals(EXPECTED_CUTOFF, cutoffCaptor.getValue()),
                () -> assertEquals(0, batchLimit.getPageNumber()),
                () -> assertEquals(500, batchLimit.getPageSize())
        );

        verify(refreshTokenRepository).deleteAllByIdInBatch(candidateIds);
    }

    @Test
    void shouldSkipDeleteWhenNoTokensArePastRetention() {
        when(refreshTokenRepository.findCleanupCandidateIds(
                any(LocalDateTime.class),
                any(Pageable.class)
        )).thenReturn(List.of());

        int deletedTokenCount = refreshTokenCleanupService.deleteExpiredTokensPastRetention();

        assertEquals(0, deletedTokenCount);

        verify(refreshTokenRepository, never()).deleteAllByIdInBatch(any());
    }
}
