package com.driftify.auth.passwordreset.repository;

import com.driftify.auth.passwordreset.model.PasswordResetToken;
import jakarta.persistence.LockModeType;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

@Repository
public interface PasswordResetTokenRepository extends JpaRepository<PasswordResetToken, Long> {

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("""
            SELECT token
            FROM PasswordResetToken token
            WHERE token.tokenHash = :tokenHash
            """)
    Optional<PasswordResetToken> findByTokenHashForUpdate(@Param("tokenHash") String tokenHash);

    @Query("""
            SELECT token.user.id
            FROM PasswordResetToken token
            WHERE token.tokenHash = :tokenHash
            """)
    Optional<Long> findUserIdByTokenHash(@Param("tokenHash") String tokenHash);

    @Modifying(flushAutomatically = true)
    @Query("""
            UPDATE PasswordResetToken token
            SET token.invalidatedAt = :invalidatedAt,
                token.version = token.version + 1
            WHERE token.user.id = :userId
              AND token.usedAt IS NULL
              AND token.invalidatedAt IS NULL
            """)
    int invalidateOutstandingUserTokens(
            @Param("userId") Long userId,
            @Param("invalidatedAt") LocalDateTime invalidatedAt
    );

    @Query("""
            SELECT token.id
            FROM PasswordResetToken token
            WHERE COALESCE(token.usedAt, token.invalidatedAt, token.expiresAt) <= :cleanupCutoff
            ORDER BY COALESCE(token.usedAt, token.invalidatedAt, token.expiresAt), token.id
            """)
    List<Long> findCleanupCandidateIds(
            @Param("cleanupCutoff") LocalDateTime cleanupCutoff,
            Pageable pageable
    );
}
