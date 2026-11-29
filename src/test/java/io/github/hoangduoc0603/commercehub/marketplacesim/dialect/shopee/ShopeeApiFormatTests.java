package io.github.hoangduoc0603.commercehub.marketplacesim.dialect.shopee;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import org.junit.jupiter.api.Test;

import io.github.hoangduoc0603.commercehub.marketplacesim.SimTestSupport;
import tools.jackson.databind.JsonNode;

// SIM-01: đường dẫn, tham số và dạng response đúng tài liệu, để adapter viết cho sim chạy với Shopee thật chỉ bằng
// cách đổi base URL và khóa. So tên khóa với "Response Example" chép nguyên văn (ShopeeDocFixtures).
class ShopeeApiFormatTests extends SimTestSupport {

    private static final Pattern JSON_KEY = Pattern.compile("\"([a-z_]+)\"\\s*:");

    @Test
    void SIM01_tokenGetResponseHasTheDocumentedKeys() {
        TestApp app = createApp(null);
        long shopId = createShop();

        JsonNode response = tokenGet(app, shopId, authorize(app, shopId)).json();

        assertThat(keys(response)).isEqualTo(keysOf(ShopeeDocFixtures.GET_ACCESS_TOKEN_RESPONSE_EXAMPLE));
        assertThat(response.get("error").asString()).isEmpty();
        assertThat(response.get("access_token").asString()).matches("[0-9a-f]{32}");
        assertThat(response.get("refresh_token").asString()).matches("[0-9a-f]{32}");
        assertThat(response.get("shop_id_list").get(0).asLong()).isEqualTo(shopId);
        // AS-11 mặc định: giây, như hướng dẫn và như ví dụ của refresh (14400).
        assertThat(response.get("expire_in").asLong()).isEqualTo(14400);
    }

    @Test
    void SIM01_refreshResponseHasTheDocumentedKeysAndTypes() {
        Connected c = connect();

        JsonNode response = refresh(c.app(), c.shopId(), c.tokens().refreshToken()).json();
        JsonNode documented = json.readTree(ShopeeDocFixtures.REFRESH_ACCESS_TOKEN_RESPONSE_EXAMPLE);

        assertThat(keys(response)).isEqualTo(keys(documented));
        documented.properties().forEach(entry ->
                assertThat(response.get(entry.getKey()).getNodeType()).as(entry.getKey())
                        .isEqualTo(entry.getValue().getNodeType()));
        assertThat(response.get("partner_id").asLong()).isEqualTo(c.app().partnerId());
        assertThat(response.get("shop_id").asLong()).isEqualTo(c.shopId());
        assertThat(response.get("expire_in").asLong()).isEqualTo(documented.get("expire_in").asLong());
    }

    @Test
    void SIM01_errorResponseHasTheDocumentedKeys() {
        Connected c = connect();
        refresh(c.app(), c.shopId(), c.tokens().refreshToken());

        JsonNode error = refresh(c.app(), c.shopId(), c.tokens().refreshToken()).json();

        assertThat(keys(error)).isEqualTo(keysOf(ShopeeDocFixtures.REFRESH_ACCESS_TOKEN_ERROR_EXAMPLE));
    }

    @Test
    void SIM01_getShopInfoReturnsShopAndAuthorizationTimes() {
        Connected c = connect();

        JsonNode info = shopGet(c.app(), GET_SHOP_INFO, c.shopId(), c.tokens().accessToken()).json();

        assertThat(info.get("error").asString()).isEmpty();
        assertThat(info.get("shop_name").asString()).isEqualTo("test shop");
        assertThat(info.get("region").asString()).isEqualTo("VN");
        assertThat(info.get("status").asString()).isEqualTo("NORMAL");
        assertThat(info.get("auth_time").asLong()).isEqualTo(now());
        assertThat(info.get("is_cb").asBoolean()).isFalse();
    }

    @Test
    void SIM01_unknownApiPathReturnsTheDocumentedError() {
        assertShopeeError(get(apiBase + "/api/v2/product/does_not_exist?partner_id=1"), 400, "error_param",
                "Permission denied. This API is currently offline or the request path is incorrect.");
    }

    @Test
    void SIM01_partnerIdInBodyMustMatchQuery() {
        TestApp app = createApp(null);
        long shopId = createShop();

        Response response = publicPost(app, TOKEN_GET,
                Map.of("code", authorize(app, shopId), "partner_id", app.partnerId() + 1, "shop_id", shopId));

        assertShopeeError(response, 400, "error_param",
                "Wrong parameters, detail: partner_id in body does not match partner_id in query.");
    }

    // Mọi cặp (error, message) sim trả đều chép nguyên văn từ một bảng mã lỗi hay "Error Example" của tài liệu.
    @Test
    void SIM01_everyErrorTheSimulatorReturnsIsDocumentedVerbatim() {
        Set<String> documented = new LinkedHashSet<>();
        for (String[][] table : new String[][][] {ShopeeDocFixtures.COMMON_ERRORS,
                ShopeeDocFixtures.BUSINESS_ERRORS_TOKEN_GET, ShopeeDocFixtures.BUSINESS_ERRORS_REFRESH}) {
            for (String[] row : table) {
                documented.add(row[0] + " | " + row[1]);
            }
        }
        JsonNode example = json.readTree(ShopeeDocFixtures.REFRESH_ACCESS_TOKEN_ERROR_EXAMPLE);
        documented.add(example.get("error").asString() + " | " + example.get("message").asString());

        for (ShopeeError e : ShopeeError.values()) {
            assertThat(documented).as(e.name()).contains(e.error() + " | " + e.message().replace("%s", "{msg}"));
        }
    }

    private static Set<String> keys(JsonNode node) {
        Set<String> keys = new LinkedHashSet<>();
        node.propertyNames().forEach(keys::add);
        return keys;
    }

    // Ví dụ get_access_token trong tài liệu là JSON hỏng (thiếu dấu phẩy), nên lấy tên khóa bằng regex.
    private static Set<String> keysOf(String documentedExample) {
        Set<String> keys = new LinkedHashSet<>();
        Matcher matcher = JSON_KEY.matcher(documentedExample);
        while (matcher.find()) {
            keys.add(matcher.group(1));
        }
        return keys;
    }
}
