package io.github.hoangduoc0603.commercehub.marketplacesim;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.ConfigurationPropertiesScan;

// Một deployable gồm lõi chung (core: App, Shop, ủy quyền, token) và phương ngữ Shopee (dialect.shopee: đường dẫn, ký,
// mã lỗi, thời hạn). Dialect TikTok thêm ở G2 (spec G1 mục marketplace-sim).
@SpringBootApplication
@ConfigurationPropertiesScan
public class MarketplaceSimApplication {

    public static void main(String[] args) {
        SpringApplication.run(MarketplaceSimApplication.class, args);
    }
}
