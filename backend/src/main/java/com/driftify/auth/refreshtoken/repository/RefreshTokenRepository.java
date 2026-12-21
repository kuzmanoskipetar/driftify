package com.driftify.auth.refreshtoken.repository;

import com.driftify.auth.refreshtoken.model.RefreshToken;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Repository;

import java.util.Optional;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

import com.driftify.auth.refreshtoken.model.enumeration.RefreshTokenRevocationReason;

@Repository
public interface RefreshTokenRepository extends JpaRepository<RefreshToken, Long> {

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("""
            SELECT token
            FROM RefreshToken token
            WHERE token.tokenHash = :tokenHash
            """)
    Optional<RefreshToken> findByTokenHashForUpdate(@Param("tokenHash") String tokenHash);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("""
            SELECT token
            FROM RefreshToken token
            WHERE token.familyId = :familyId
              AND token.revokedAt IS NULL
            """)
    List<RefreshToken> lockActiveFamilyTokens(@Param("familyId") UUID familyId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("""
            SELECT token
            FROM RefreshToken token
            WHERE token.user.id = :userId
              AND token.revokedAt IS NULL
            """)
    List<RefreshToken> lockActiveUserTokens(@Param("userId") Long userId);

    @Modifying
    @Query("""
            UPDATE RefreshToken token
            SET token.revokedAt = :revokedAt,
                token.revocationReason = :revocationReason,
                token.version = token.version + 1
            WHERE token.familyId = :familyId
              AND token.revokedAt IS NULL
            """)
    int revokeActiveFamilyTokens(
            @Param("familyId") UUID familyId,
            @Param("revokedAt") LocalDateTime revokedAt,
            @Param("revocationReason") RefreshTokenRevocationReason revocationReason
    );

    @Modifying
    @Query("""
            UPDATE RefreshToken token
            SET token.revokedAt = :revokedAt,
                token.revocationReason = :revocationReason,
                token.version = token.version + 1
            WHERE token.user.id = :userId
              AND token.revokedAt IS NULL
            """)
    int revokeActiveUserTokens(
            @Param("userId") Long userId,
            @Param("revokedAt") LocalDateTime revokedAt,
            @Param("revocationReason") RefreshTokenRevocationReason revocationReason
    );

    @Query("""
            SELECT token.id
            FROM RefreshToken token
            WHERE token.expiresAt <= :cleanupCutoff
            ORDER BY token.expiresAt ASC, token.id ASC
            """)
    List<Long> findCleanupCandidateIds(
            @Param("cleanupCutoff") LocalDateTime cleanupCutoff,
            Pageable pageable
    );
}
