package io.github.hoangduoc0603.commercehub.marketplacesim.core;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Duration;
import java.util.HashSet;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;

import io.github.hoangduoc0603.commercehub.marketplacesim.SimTestSupport;
import tools.jackson.databind.JsonNode;

// SIM-03: một sim phục vụ nhiều App và ít nhất 5 000 Shop, dữ liệu mỗi Shop riêng.
class ShopSeedTests extends SimTestSupport {

    @Test
    void SIM03_seedsFiveThousandShopsInOneRequest() {
        long started = System.nanoTime();
        Response response = adminPost("/admin/shops/batch", Map.of("count", 5000, "namePrefix", "Seed"));
        Duration took = Duration.ofNanos(System.nanoTime() - started);

        assertThat(response.status()).as(response.body()).isEqualTo(201);
        JsonNode ids = response.json().get("shopIds");
        assertThat(ids).hasSize(5000);
        HashSet<Long> distinct = new HashSet<>();
        ids.forEach(id -> distinct.add(id.asLong()));
        assertThat(distinct).hasSize(5000);
        // Ngưỡng rộng để bắt hồi quy cỡ "mỗi Shop một round-trip", không phải số đo hiệu năng.
        assertThat(took).isLessThan(Duration.ofSeconds(30));

        // Shop vừa seed ủy quyền được như Shop tạo lẻ.
        TestApp app = createApp(null);
        long last = ids.get(4999).asLong();
        assertThat(tokenGet(app, last, authorize(app, last)).status()).isEqualTo(200);
    }

    @Test
    void SIM03_batchSizeIsBounded() {
        assertThat(adminPost("/admin/shops/batch", Map.of("count", 10_001)).status()).isEqualTo(400);
        assertThat(adminPost("/admin/shops/batch", Map.of("count", 0)).status()).isEqualTo(400);
    }

    // Mỗi App × Shop có token riêng: token của Shop này không mở được Shop khác, token của App này không dùng được
    // với App khác dù cùng Shop.
    @Test
    void SIM03_tokensAreScopedToOneAppAndOneShop() {
        TestApp app = createApp(null);
        TestApp otherApp = createApp(null);
        List<Long> shops = List.of(createShop(), createShop());
        Tokens first = tokens(tokenGet(app, shops.get(0), authorize(app, shops.get(0))));
        tokens(tokenGet(app, shops.get(1), authorize(app, shops.get(1))));
        tokens(tokenGet(otherApp, shops.get(0), authorize(otherApp, shops.get(0))));

        assertShopeeError(shopGet(app, GET_SHOP_INFO, shops.get(1), first.accessToken()), 403,
                "invalid_acceess_token", "Invalid access_token, please have a check.");
        assertShopeeError(shopGet(otherApp, GET_SHOP_INFO, shops.get(0), first.accessToken()), 403,
                "invalid_acceess_token", "Invalid access_token, please have a check.");
    }

    @Test
    void SIM03_shopApiForAShopThatNeverAuthorizedTheAppIsRejected() {
        Connected c = connect();
        long stranger = createShop();

        assertShopeeError(shopGet(c.app(), GET_SHOP_INFO, stranger, c.tokens().accessToken()), 403,
                "error_auth", "Invalid partner_id or shopid.");
    }

    @Test
    void SIM03_appCanBeCreatedWithAFixedPartnerIdAndKeyOnce() {
        long partnerId = 4_200_000_000L + (System.nanoTime() % 1_000_000);
        Map<String, Object> body = Map.of("name", "lab connector", "partnerId", partnerId,
                "partnerKey", "lab-partner-key-0123456789");

        Response created = adminPost("/admin/apps", body);
        Response again = adminPost("/admin/apps", body);

        assertThat(created.status()).isEqualTo(201);
        assertThat(created.json().get("partnerId").asLong()).isEqualTo(partnerId);
        assertThat(again.status()).isEqualTo(409);
    }
}
