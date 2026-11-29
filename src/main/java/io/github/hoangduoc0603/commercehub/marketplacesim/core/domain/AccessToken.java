package io.github.hoangduoc0603.commercehub.marketplacesim.core.domain;

import java.time.Instant;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

@Entity
@Table(name = "access_token")
public class AccessToken {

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

    protected AccessToken() {
    }

    public AccessToken(String token, long partnerId, long shopId, Instant createdAt, Instant expiresAt) {
        this.token = token;
        this.partnerId = partnerId;
        this.shopId = shopId;
        this.createdAt = createdAt;
        this.expiresAt = expiresAt;
    }

    public String token() {
        return token;
    }

    public boolean isValidFor(long partnerId, long shopId, Instant now) {
        return this.partnerId == partnerId && this.shopId == shopId && expiresAt.isAfter(now);
    }
}
