package io.github.hoangduoc0603.commercehub.marketplacesim.core.domain;

import java.io.Serializable;
import java.time.Instant;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.IdClass;
import jakarta.persistence.Table;

// Quan hệ ủy quyền App × Shop, có hạn do nhà bán chọn (SIM-05). Ghi bằng upsert native ở repository.
@Entity
@Table(name = "shop_authorization")
@IdClass(ShopAuthorization.Key.class)
public class ShopAuthorization {

    public record Key(long partnerId, long shopId) implements Serializable {
        // JPA cần constructor không tham số cho IdClass.
        public Key() {
            this(0, 0);
        }
    }

    @Id
    @Column(name = "partner_id")
    private long partnerId;

    @Id
    @Column(name = "shop_id")
    private long shopId;

    @Column(name = "auth_time", nullable = false)
    private Instant authTime;

    @Column(name = "expire_time", nullable = false)
    private Instant expireTime;

    protected ShopAuthorization() {
    }

    public long partnerId() {
        return partnerId;
    }

    public long shopId() {
        return shopId;
    }

    public Instant authTime() {
        return authTime;
    }

    public Instant expireTime() {
        return expireTime;
    }

    public boolean isExpiredAt(Instant now) {
        return !expireTime.isAfter(now);
    }
}
