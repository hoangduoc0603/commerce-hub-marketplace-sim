package io.github.hoangduoc0603.commercehub.marketplacesim.dialect.shopee;

import java.time.Duration;
import java.util.Map;

import org.springframework.boot.context.properties.ConfigurationProperties;

// Lớp một của cấu hình Shopee (application.yaml, khóa sim.shopee). Nguồn từng con số: application.yaml và
// docs/research/2026-11-shopee-auth.md.
@ConfigurationProperties("sim.shopee")
public record ShopeeProperties(
        Duration codeTtl,
        Duration accessTokenTtl,
        Duration refreshTokenTtl,
        Duration previousAccessTokenGrace,
        Duration timestampTolerance,
        Duration maxAuthorization,
        ExpireInFormat expireInFormat,
        Map<String, Integer> errorHttpStatus,
        Duration futureTimestampTolerance,
        RedirectDomainMatch redirectDomainMatch,
        boolean tokenGetShopIdList) {

    // AS-11: tài liệu mâu thuẫn về expire_in. Hướng dẫn ủy quyền và mô tả field ghi "in seconds" (ví dụ refresh trả
    // 14400); ví dụ của get_access_token trả 1767001812, trông như Unix timestamp. Mặc định theo hướng dẫn.
    public enum ExpireInFormat {
        SECONDS, UNIX_TIMESTAMP
    }

    // AS-13: Redirect URL Domain khớp đúng host (EXACT) hay nhận cả subdomain (INCLUDE_SUBDOMAINS).
    public enum RedirectDomainMatch {
        EXACT, INCLUDE_SUBDOMAINS
    }
}
