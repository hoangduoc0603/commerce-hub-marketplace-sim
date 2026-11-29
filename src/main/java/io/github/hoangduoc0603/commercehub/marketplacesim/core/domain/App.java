package io.github.hoangduoc0603.commercehub.marketplacesim.core.domain;

import java.time.Instant;
import java.util.Locale;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

// App của nhà phát triển trên sàn (Shopee gọi là partner). Mỗi App có khóa ký riêng (SIM-03: nhiều App).
@Entity
@Table(name = "app")
public class App {

    @Id
    @Column(name = "partner_id")
    private long partnerId;

    @Column(name = "partner_key", nullable = false)
    private String partnerKey;

    @Column(nullable = false)
    private String name;

    // Domain của redirect_uri được phép. null: không kiểm.
    @Column(name = "redirect_domain")
    private String redirectDomain;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    protected App() {
    }

    public App(long partnerId, String partnerKey, String name, String redirectDomain, Instant createdAt) {
        this.partnerId = partnerId;
        this.partnerKey = partnerKey;
        this.name = name;
        this.redirectDomain = redirectDomain;
        this.createdAt = createdAt;
    }

    public long partnerId() {
        return partnerId;
    }

    public String partnerKey() {
        return partnerKey;
    }

    public String name() {
        return name;
    }

    public String redirectDomain() {
        return redirectDomain;
    }

    // Tài liệu Shopee chỉ kiểm domain của redirect_uri, không kiểm đường dẫn: redirect_uri có workspaceId trong path
    // dưới domain đã khai vẫn hợp lệ (docs/research/2026-11-shopee-auth.md). So host không phân biệt hoa thường.
    // Subdomain có được tính là khớp hay không: chưa xác minh (AS-13), phương ngữ chọn qua includeSubdomains.
    public boolean acceptsRedirectHost(String host, boolean includeSubdomains) {
        if (redirectDomain == null) {
            return true;
        }
        if (host == null) {
            return false;
        }
        return redirectDomain.equalsIgnoreCase(host)
                || (includeSubdomains && host.toLowerCase(Locale.ROOT).endsWith("." + redirectDomain.toLowerCase(Locale.ROOT)));
    }
}
