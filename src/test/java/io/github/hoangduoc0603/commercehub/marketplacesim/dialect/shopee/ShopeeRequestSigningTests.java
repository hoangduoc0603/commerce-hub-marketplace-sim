package io.github.hoangduoc0603.commercehub.marketplacesim.dialect.shopee;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Duration;
import java.util.Map;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import io.github.hoangduoc0603.commercehub.marketplacesim.SimTestSupport;

// SIM-06 qua HTTP: request ký sai hoặc timestamp lệch quá 5 phút bị từ chối, đúng mã lỗi của bảng Common Error Codes.
class ShopeeRequestSigningTests extends SimTestSupport {

    @Test
    void SIM06_wrongSignIsRejected() {
        Connected c = connect();
        long timestamp = now();
        // Ký bằng khóa của App khác.
        TestApp impostor = new TestApp(c.app().partnerId(), createApp(null).partnerKey());
        String url = publicUrl(impostor, TOKEN_REFRESH, timestamp);

        assertShopeeError(postJson(url, Map.of("refresh_token", c.tokens().refreshToken(),
                "partner_id", c.app().partnerId(), "shop_id", c.shopId())), 403, "error_sign", "Wrong sign.");
        // Refresh token không bị tiêu bởi request bị từ chối.
        assertThat(refresh(c.app(), c.shopId(), c.tokens().refreshToken()).status()).isEqualTo(200);
    }

    @Test
    void SIM06_shopApiSignCoversAccessTokenAndShopId() {
        Connected c = connect();
        long timestamp = now();
        // Ký như Public API (thiếu access_token và shop_id trong base string).
        String sign = ShopeeSigner.sign(c.app().partnerKey(),
                ShopeeSigner.publicBaseString(c.app().partnerId(), GET_SHOP_INFO, timestamp));

        Response response = get(apiBase + GET_SHOP_INFO + "?partner_id=" + c.app().partnerId() + "&timestamp="
                + timestamp + "&access_token=" + c.tokens().accessToken() + "&shop_id=" + c.shopId() + "&sign=" + sign);

        assertShopeeError(response, 403, "error_sign", "Wrong sign.");
    }

    @Test
    void SIM06_timestampOlderThanFiveMinutesIsRejected() {
        Connected c = connect();
        long fiveMinutesAgo = now() - Duration.ofMinutes(5).toSeconds();

        Response atLimit = postJson(publicUrl(c.app(), TOKEN_REFRESH, fiveMinutesAgo),
                Map.of("refresh_token", c.tokens().refreshToken(), "partner_id", c.app().partnerId(),
                        "shop_id", c.shopId()));
        assertThat(atLimit.status()).as(atLimit.body()).isEqualTo(200);

        Response tooOld = postJson(publicUrl(c.app(), TOKEN_REFRESH, fiveMinutesAgo - 1),
                Map.of("refresh_token", tokens(atLimit).refreshToken(), "partner_id", c.app().partnerId(),
                        "shop_id", c.shopId()));
        assertShopeeError(tooOld, 400, "error_param", "Timestamp is expired.");
    }

    @Test
    void SIM06_timestampMoreThanFiveMinutesInTheFutureIsRejected() {
        TestApp app = createApp(null);
        long future = now() + Duration.ofMinutes(5).toSeconds() + 1;

        assertShopeeError(postJson(publicUrl(app, TOKEN_GET, future), Map.of()), 400, "error_param",
                "Timestamp is expired.");
    }

    @ParameterizedTest
    @CsvSource(delimiter = '|', textBlock = """
            timestamp=1&sign=x                    | error_param | There is no partner_id in query.
            partner_id=1&sign=x                   | error_param | no timestamp
            partner_id=1&timestamp=1              | error_param | There is no sign in query.
            partner_id=abc&timestamp=1&sign=x     | error_param | Partner_id is invalid, should be an integer between 0 and 4294967295.
            partner_id=1&timestamp=-1&sign=x      | error_param | Timestamp is invalid, should be an integer between 0 and 4294967295.
            partner_id=4294967296&timestamp=1&sign=x | error_param | Partner_id is invalid, should be an integer between 0 and 4294967295.
            """)
    void SIM06_missingOrMalformedCommonParametersAreRejected(String query, String error, String message) {
        assertShopeeError(postJson(apiBase + TOKEN_GET + "?" + query, Map.of()), 400, error, message);
    }

    @Test
    void SIM06_unknownPartnerIsRejected() {
        TestApp ghost = new TestApp(4_294_000_000L, "0123456789abcdef0123456789abcdef");

        assertShopeeError(postJson(publicUrl(ghost, TOKEN_GET, now()), Map.of()), 403, "error_auth",
                "partner_id is invalid");
    }

    @Test
    void SIM06_shopApiWithoutAccessTokenOrShopIdIsRejected() {
        TestApp app = createApp(null);
        long timestamp = now();
        String base = apiBase + GET_SHOP_INFO + "?partner_id=" + app.partnerId() + "&timestamp=" + timestamp
                + "&sign=x";

        assertShopeeError(get(base + "&shop_id=1"), 400, "error_param", "There is no access_token in query.");
        assertShopeeError(get(base + "&access_token=x"), 400, "error_param", "There is no shop_id in query.");
    }

    // Link ủy quyền cũ ký kiểu Public API: sai chữ ký thì không mở trang.
    @Test
    void SIM06_legacyAuthLinkRequiresAValidSign() {
        TestApp app = createApp(null);
        String path = "/api/v2/shop/auth_partner";
        String signed = publicUrl(app, path, now()) + "&redirect=" + enc(REDIRECT_URI);

        assertThat(get(signed).status()).isEqualTo(200);
        assertThat(get(signed).body()).contains("Confirm Authorization");
        assertShopeeError(get(signed.replaceFirst("sign=[0-9a-f]+", "sign=" + "0".repeat(64))), 403,
                "error_sign", "Wrong sign.");
    }
}
