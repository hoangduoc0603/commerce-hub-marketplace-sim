package io.github.hoangduoc0603.commercehub.marketplacesim.core.domain;

import java.time.Instant;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

@Entity
@Table(name = "shop")
public class Shop {

    @Id
    @Column(name = "shop_id")
    private long shopId;

    @Column(nullable = false)
    private String name;

    @Column(nullable = false)
    private String region;

    @Column(nullable = false)
    private String status;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    protected Shop() {
    }

    public Shop(long shopId, String name, String region, Instant createdAt) {
        this.shopId = shopId;
        this.name = name;
        this.region = region;
        this.status = "NORMAL";
        this.createdAt = createdAt;
    }

    public long shopId() {
        return shopId;
    }

    public String name() {
        return name;
    }

    public String region() {
        return region;
    }

    public String status() {
        return status;
    }
}
