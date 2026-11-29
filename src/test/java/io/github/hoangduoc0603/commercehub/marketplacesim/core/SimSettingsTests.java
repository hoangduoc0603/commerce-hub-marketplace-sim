package io.github.hoangduoc0603.commercehub.marketplacesim.core;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.Map;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import io.github.hoangduoc0603.commercehub.marketplacesim.SimTestSupport;
import tools.jackson.databind.JsonNode;

// SIM-02: giả định AS-xx chỉnh được ở hai lớp. Lớp một là application.yaml (sim.shopee.*), lớp hai là admin API lưu DB,
// thắng lớp một, có hiệu lực ngay ở request kế tiếp; xóa ghi đè thì quay về lớp một.
class SimSettingsTests extends SimTestSupport {

    // Context dùng chung cho cả bộ test: trả cấu hình về mặc định để không ảnh hưởng test khác.
    @AfterEach
    void resetOverrides() {
        adminDelete("/admin/settings/shopee.expire-in-format");
        adminDelete("/admin/settings/shopee.max-authorization");
        adminDelete("/admin/settings/shopee.error-http-status.error_sign");
        adminDelete("/admin/settings/shopee.future-timestamp-tolerance");
        adminDelete("/admin/settings/shopee.redirect-domain-match");
        adminDelete("/admin/settings/shopee.token-get-shop-id-list");
    }

    // AS-13: ba chi tiết tài liệu không nói rõ, mỗi chi tiết một giá trị ghi đè.
    @Test
    void SIM02_futureTimestampToleranceIsConfigurable() {
        TestApp app = createApp(null);
        long oneMinuteAhead = now() + 60;
        // Qua được kiểm timestamp: lỗi tiếp theo là body rỗng, không phải timestamp.
        assertThat(postJson(publicUrl(app, TOKEN_GET, oneMinuteAhead), Map.of()).json().get("message").asString())
                .isEqualTo("Wrong parameters, detail: code is required.");

        adminPut("/admin/settings/shopee.future-timestamp-tolerance", Map.of("value", "30s"));

        assertShopeeError(postJson(publicUrl(app, TOKEN_GET, oneMinuteAhead), Map.of()), 400, "error_param",
                "Timestamp is expired.");
    }

    @Test
    void SIM02_redirectDomainCanIncludeSubdomains() {
        TestApp app = createApp("seller.test");
        long shopId = createShop();
        String subdomain = "https://lab.seller.test/w/1/shops/callback";
        assertThat(confirm(app, shopId, 30, subdomain, null).status()).isEqualTo(400);

        adminPut("/admin/settings/shopee.redirect-domain-match", Map.of("value", "INCLUDE_SUBDOMAINS"));

        assertThat(confirm(app, shopId, 30, subdomain, null).status()).isEqualTo(302);
        // Hậu tố không phải subdomain thì vẫn không khớp.
        assertThat(confirm(app, shopId, 30, "https://evilseller.test/cb", null).status()).isEqualTo(400);
    }

    @Test
    void SIM02_shopIdListInTokenGetCanBeTurnedOff() {
        TestApp app = createApp(null);
        long shopId = createShop();

        adminPut("/admin/settings/shopee.token-get-shop-id-list", Map.of("value", "false"));

        JsonNode response = tokenGet(app, shopId, authorize(app, shopId)).json();
        assertThat(response.has("shop_id_list")).isFalse();
        assertThat(response.get("access_token").asString()).matches("[0-9a-f]{32}");
    }

    @Test
    void SIM02_overrideOfExpireInFormatWinsOverConfigAndResetRestoresIt() {
        TestApp app = createApp(null);
        long shopId = createShop();
        assertThat(tokenGet(app, shopId, authorize(app, shopId)).json().get("expire_in").asLong()).isEqualTo(14400);

        Response put = adminPut("/admin/settings/shopee.expire-in-format", Map.of("value", "UNIX_TIMESTAMP"));
        assertThat(put.status()).as(put.body()).isEqualTo(200);
        assertThat(put.json().get("source").asString()).isEqualTo("OVERRIDE");

        // AS-11 lựa chọn thứ hai: Unix timestamp lúc access token hết hạn, như ví dụ của get_access_token.
        long expected = now() + 14400;
        assertThat(tokenGet(app, shopId, authorize(app, shopId)).json().get("expire_in").asLong()).isEqualTo(expected);

        assertThat(adminDelete("/admin/settings/shopee.expire-in-format").status()).isEqualTo(204);
        assertThat(tokenGet(app, shopId, authorize(app, shopId)).json().get("expire_in").asLong()).isEqualTo(14400);
    }

    @Test
    void SIM02_maxAuthorizationCanBeLoweredAtRuntime() {
        TestApp app = createApp(null);
        long shopId = createShop();

        adminPut("/admin/settings/shopee.max-authorization", Map.of("value", "30d"));

        assertThat(confirm(app, shopId, 31, REDIRECT_URI, null).status()).isEqualTo(400);
        assertThat(confirm(app, shopId, 30, REDIRECT_URI, null).status()).isEqualTo(302);
    }

    @Test
    void SIM02_errorHttpStatusCanBeOverridden() {
        TestApp app = createApp(null);
        adminPut("/admin/settings/shopee.error-http-status.error_sign", Map.of("value", "401"));

        String url = publicUrl(app, TOKEN_GET, now()).replaceFirst("sign=[0-9a-f]+", "sign=" + "0".repeat(64));

        assertShopeeError(postJson(url, Map.of()), 401, "error_sign", "Wrong sign.");
    }

    @Test
    void SIM02_listShowsEverySettingWithItsSource() {
        JsonNode list = send(java.net.http.HttpRequest.newBuilder(java.net.URI.create(adminBase + "/admin/settings"))
                .GET().build()).json();

        JsonNode maxAuthorization = find(list, "shopee.max-authorization");
        assertThat(maxAuthorization.get("value").asString()).isEqualTo("365d");
        assertThat(maxAuthorization.get("source").asString()).isEqualTo("CONFIG");
        assertThat(find(list, "shopee.error-http-status.invalid_acceess_token").get("value").asString())
                .isEqualTo("403");
    }

    @Test
    void SIM02_invalidValueOrUnknownKeyIsRejected() {
        Response invalid = adminPut("/admin/settings/shopee.expire-in-format", Map.of("value", "MINUTES"));
        Response unknown = adminPut("/admin/settings/shopee.nope", Map.of("value", "1"));
        Response badStatus = adminPut("/admin/settings/shopee.error-http-status.error_sign", Map.of("value", "200"));

        assertThat(invalid.status()).isEqualTo(400);
        assertThat(unknown.status()).isEqualTo(404);
        assertThat(badStatus.status()).isEqualTo(400);
        assertThat(invalid.headers().firstValue("Content-Type").orElseThrow()).startsWith("application/problem+json");
    }

    private static JsonNode find(JsonNode list, String key) {
        for (JsonNode node : list) {
            if (node.get("key").asString().equals(key)) {
                return node;
            }
        }
        throw new AssertionError("missing setting " + key);
    }
}
