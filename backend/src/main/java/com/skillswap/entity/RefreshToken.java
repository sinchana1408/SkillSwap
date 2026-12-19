package com.skillswap.entity;

import jakarta.persistence.*;
import java.time.LocalDateTime;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;
import com.fasterxml.jackson.annotation.JsonIgnore;

@Entity
@Table(name = "refresh_tokens")
public class RefreshToken extends IdentifiedEntity {
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "user_id", nullable = false)
    private User user;
    @JsonIgnore @Column(name = "token_hash", length = 64, nullable = false)
    private String tokenHash;
    @Column(name = "family_id", length = 64, nullable = false)
    private String familyId;
    @Column(name = "expires_at", nullable = false)
    private LocalDateTime expiresAt;
    @Column(name = "revoked_at")
    private LocalDateTime revokedAt;

    protected RefreshToken() {}

    public RefreshToken(User user, String tokenHash, String familyId, LocalDateTime expiresAt, LocalDateTime revokedAt) {
        this.user = user;
        this.tokenHash = tokenHash;
        this.familyId = familyId;
        this.expiresAt = expiresAt;
        this.revokedAt = revokedAt;
    }

    public User getUser() { return user; }
    public String getFamilyId() { return familyId; }
    public LocalDateTime getExpiresAt() { return expiresAt; }
    public LocalDateTime getRevokedAt() { return revokedAt; }

    public void revoke(LocalDateTime time) { this.revokedAt = time; }
}

