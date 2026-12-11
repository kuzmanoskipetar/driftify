package com.driftify.repository;

import com.driftify.model.EmailVerificationToken;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
@Repository
public interface EmailVerificationTokenRepository extends JpaRepository<EmailVerificationToken, Long> {

    @Modifying(flushAutomatically = true)
    @Query("""
            UPDATE EmailVerificationToken token
            SET token.invalidatedAt = :invalidatedAt,
                token.version = token.version + 1
            WHERE token.user.id = :userId
              AND token.verifiedAt IS NULL
              AND token.invalidatedAt IS NULL
            """)
    int invalidateOutstandingUserTokens(
            @Param("userId") Long userId,
            @Param("invalidatedAt") LocalDateTime invalidatedAt
    );
}
