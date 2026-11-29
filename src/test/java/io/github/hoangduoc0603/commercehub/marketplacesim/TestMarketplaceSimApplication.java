package io.github.hoangduoc0603.commercehub.marketplacesim;

import org.springframework.boot.SpringApplication;

// Chạy sim trên máy với PostgreSQL và PgBouncer của Testcontainers: ./gradlew bootTestRun
// Không đặt server.port=0 ở đây: bootTestRun không nạp src/test/resources/config (chỉ test nạp), nên dùng cổng thật
// 8080 (API Shopee, trang ủy quyền), 8082 (admin), 8081 (Actuator). DB mới mỗi lần chạy.
public class TestMarketplaceSimApplication {

    public static void main(String[] args) {
        SpringApplication.from(MarketplaceSimApplication::main).with(TestcontainersConfiguration.class).run(args);
    }
}
