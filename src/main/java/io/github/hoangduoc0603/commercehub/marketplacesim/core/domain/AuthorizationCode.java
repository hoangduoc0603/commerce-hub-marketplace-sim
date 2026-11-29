package io.github.hoangduoc0603.commercehub.marketplacesim.core.domain;

import java.time.Instant;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

// Mã ủy quyền dùng một lần (SIM-04). Đánh dấu đã dùng bằng UPDATE có điều kiện ở repository, không qua setter:
// đọc rồi ghi trong JPA để hai request cùng code lọt cả hai.
@Entity
@Table(name = "authorization_code")
public class AuthorizationCode {

    @Id
    private String code;

    @Column(name = "partner_id", nullable = false)
    private long partnerId;

    @Column(name = "shop_id", nullable = false)
    private long shopId;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    @Column(name = "expires_at", nullable = false)
    private Instant expiresAt;

    @Column(name = "authorization_expires_at", nullable = false)
    private Instant authorizationExpiresAt;

    @Column(name = "used_at")
    private Instant usedAt;

    protected AuthorizationCode() {
    }

    public AuthorizationCode(String code, long partnerId, long shopId, Instant createdAt, Instant expiresAt,
            Instant authorizationExpiresAt) {
        this.code = code;
        this.partnerId = partnerId;
        this.shopId = shopId;
        this.createdAt = createdAt;
        this.expiresAt = expiresAt;
        this.authorizationExpiresAt = authorizationExpiresAt;
    }

    public String code() {
        return code;
    }

    public long partnerId() {
        return partnerId;
    }

    public long shopId() {
        return shopId;
    }

    public Instant authorizationExpiresAt() {
        return authorizationExpiresAt;
    }
}
