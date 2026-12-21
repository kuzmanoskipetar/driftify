package com.driftify.auth.refreshtoken.model;

import com.driftify.auth.refreshtoken.model.enumeration.RefreshTokenRevocationReason;
import com.driftify.user.model.User;
import jakarta.persistence.*;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import lombok.*;

import java.time.LocalDateTime;
import java.util.UUID;

@Entity
@Table(
        name = "refresh_tokens",
        uniqueConstraints = @UniqueConstraint(
                name = "uq_refresh_tokens_token_hash",
                columnNames = "token_hash"
        )
)
@NoArgsConstructor
@AllArgsConstructor
@Getter
@Setter
@Builder
public class RefreshToken {

    @Id
    @GeneratedValue(
            strategy = GenerationType.SEQUENCE,
            generator = "refresh_tokens_generator"
    )
    @SequenceGenerator(
            name = "refresh_tokens_generator",
            sequenceName = "refresh_tokens_seq"
    )
    private Long id;

    @NotNull
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(
            name = "user_id",
            nullable = false,
            updatable = false,
            foreignKey = @ForeignKey(name = "fk_refresh_tokens_user")
    )
    private User user;

    @NotNull
    @Pattern(regexp = "^[0-9a-f]{64}$")
    @Column(name = "token_hash", nullable = false, length = 64, updatable = false)
    private String tokenHash;

    @NotNull
    @Column(name = "family_id", nullable = false, updatable = false)
    private UUID familyId;

    @NotNull
    @Column(name = "expires_at", nullable = false, updatable = false)
    private LocalDateTime expiresAt;

    @NotNull
    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @Column(name = "revoked_at")
    private LocalDateTime revokedAt;

    @Enumerated(EnumType.STRING)
    @Column(name = "revocation_reason", length = 50)
    private RefreshTokenRevocationReason revocationReason;

    @Version
    @Column(nullable = false)
    private Long version;
}
