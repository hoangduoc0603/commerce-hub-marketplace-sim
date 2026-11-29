package io.github.hoangduoc0603.commercehub.marketplacesim.core.domain;

import java.time.Instant;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

// Một giá trị ghi đè giả định qua admin API (SIM-02, lớp thứ hai).
@Entity
@Table(name = "sim_setting")
public class SimSetting {

    @Id
    private String key;

    @Column(nullable = false)
    private String value;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    protected SimSetting() {
    }

    public SimSetting(String key, String value, Instant updatedAt) {
        this.key = key;
        this.value = value;
        this.updatedAt = updatedAt;
    }

    public String key() {
        return key;
    }

    public String value() {
        return value;
    }

    public void change(String value, Instant updatedAt) {
        this.value = value;
        this.updatedAt = updatedAt;
    }
}
