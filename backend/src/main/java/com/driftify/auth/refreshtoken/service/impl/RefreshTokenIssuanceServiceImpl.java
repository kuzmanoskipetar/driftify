package com.driftify.auth.refreshtoken.service.impl;

import com.driftify.auth.refreshtoken.config.RefreshTokenProperties;
import com.driftify.auth.refreshtoken.model.RefreshToken;
import com.driftify.user.model.User;
import com.driftify.auth.refreshtoken.repository.RefreshTokenRepository;
import com.driftify.user.repository.UserRepository;
import com.driftify.auth.refreshtoken.service.RefreshTokenIssuanceService;
import com.driftify.auth.refreshtoken.service.IssuedRefreshToken;
import com.driftify.auth.refreshtoken.service.RefreshTokenGenerator;
import com.driftify.auth.refreshtoken.service.RefreshTokenHasher;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.LocalDateTime;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class RefreshTokenIssuanceServiceImpl implements RefreshTokenIssuanceService {

    private final RefreshTokenRepository refreshTokenRepository;
    private final UserRepository userRepository;
    private final RefreshTokenGenerator refreshTokenGenerator;
    private final RefreshTokenHasher refreshTokenHasher;
    private final RefreshTokenProperties refreshTokenProperties;
    private final Clock clock;

    @Override
    @Transactional
    public IssuedRefreshToken issueToken(Long userId) {
        User user = userRepository.getReferenceById(userId);
        String rawToken = refreshTokenGenerator.generate();
        String tokenHash = refreshTokenHasher.hash(rawToken);
        LocalDateTime createdAt = LocalDateTime.now(clock);
        LocalDateTime expiresAt = createdAt.plus(refreshTokenProperties.expiration());

        RefreshToken refreshToken = RefreshToken.builder()
                .user(user)
                .tokenHash(tokenHash)
                .familyId(UUID.randomUUID())
                .createdAt(createdAt)
                .expiresAt(expiresAt)
                .build();

        refreshTokenRepository.save(refreshToken);

        return new IssuedRefreshToken(rawToken, expiresAt);
    }
}
