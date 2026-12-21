package com.driftify.auth.refreshtoken.service.impl;

import com.driftify.auth.refreshtoken.config.RefreshTokenCleanupProperties;
import com.driftify.auth.refreshtoken.repository.RefreshTokenRepository;
import com.driftify.auth.refreshtoken.service.RefreshTokenCleanupService;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.LocalDateTime;
import java.util.List;

@Service
@RequiredArgsConstructor
public class RefreshTokenCleanupServiceImpl implements RefreshTokenCleanupService {

    private final RefreshTokenRepository refreshTokenRepository;
    private final RefreshTokenCleanupProperties cleanupProperties;
    private final Clock clock;

    @Override
    @Transactional
    public int deleteExpiredTokensPastRetention() {
        LocalDateTime cleanupCutoff = LocalDateTime.now(clock)
                .minus(cleanupProperties.retentionPeriod());

        PageRequest batchLimit = PageRequest.of(0, cleanupProperties.batchSize());

        List<Long> candidateIds = refreshTokenRepository.findCleanupCandidateIds(cleanupCutoff, batchLimit);

        if (candidateIds.isEmpty()) {
            return 0;
        }

        refreshTokenRepository.deleteAllByIdInBatch(candidateIds);

        return candidateIds.size();
    }
}
