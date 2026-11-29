package io.github.hoangduoc0603.commercehub.marketplacesim.core.domain;

import java.time.Instant;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

// Refresh token xoay vòng, dùng một lần (SIM-05). Đánh dấu đã dùng bằng UPDATE có điều kiện như AuthorizationCode.
@Entity
@Table(name = "refresh_token")
public class RefreshToken {

    @Id
    private String token;

    @Column(name = "partner_id", nullable = false)
    private long partnerId;

    @Column(name = "shop_id", nullable = false)
    private long shopId;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    @Column(name = "expires_at", nullable = false)
    private Instant expiresAt;

    @Column(name = "used_at")
    private Instant usedAt;

    protected RefreshToken() {
    }

    public RefreshToken(String token, long partnerId, long shopId, Instant createdAt, Instant expiresAt) {
        this.token = token;
        this.partnerId = partnerId;
        this.shopId = shopId;
        this.createdAt = createdAt;
        this.expiresAt = expiresAt;
    }

    public String token() {
        return token;
    }

    public long partnerId() {
        return partnerId;
    }

    public long shopId() {
        return shopId;
    }

    public boolean isExpiredAt(Instant now) {
        return !expiresAt.isAfter(now);
    }
}
