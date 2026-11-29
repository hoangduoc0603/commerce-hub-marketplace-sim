package io.github.hoangduoc0603.commercehub.marketplacesim.dialect.shopee;

import static org.assertj.core.api.Assertions.assertThat;

import java.nio.charset.StandardCharsets;
import java.time.Duration;

import org.junit.jupiter.api.Test;
import org.springframework.util.MultiValueMap;
import org.springframework.web.util.UriComponents;
import org.springframework.web.util.UriComponentsBuilder;
import org.springframework.web.util.UriUtils;

import io.github.hoangduoc0603.commercehub.marketplacesim.SimTestSupport;

// SIM-04: trang ủy quyền giả lập. Chọn shop, đồng ý, chuyển về redirect_uri kèm code dùng một lần, hạn 10 phút.
class ShopeeAuthorizationPageTests extends SimTestSupport {

    @Test
    void SIM04_confirmRedirectsToRedirectUriWithCodeShopIdAndState() {
        TestApp app = createApp("seller.test");
        long shopId = createShop();

        Response response = confirm(app, shopId, 365, REDIRECT_URI, "csrf state/+=");

        // Dạng của tài liệu: https://open.shopee.com/?code=xxxxxxxxxx&shop_id=xxxxxx (ShopeeDocFixtures.AUTH_REDIRECT_EXAMPLE),
        // cộng state trả nguyên văn ("returned as-is to the redirect_uri").
        assertThat(response.status()).isEqualTo(302);
        UriComponents location = UriComponentsBuilder.fromUriString(response.location()).build();
        assertThat(location.getScheme() + "://" + location.getHost() + location.getPath()).isEqualTo(REDIRECT_URI);
        MultiValueMap<String, String> query = UriComponentsBuilder.fromUriString(response.location()).build(true)
                .getQueryParams();
        assertThat(query.getFirst("code")).matches("[0-9a-f]{32}");
        assertThat(query.getFirst("shop_id")).isEqualTo(Long.toString(shopId));
        assertThat(UriUtils.decode(query.getFirst("state"), StandardCharsets.UTF_8))
                .isEqualTo("csrf state/+=");
    }

    @Test
    void SIM01_authLinkInDocumentedFormatShowsConsentPage() {
        TestApp app = createApp(null);
        // Ví dụ tài liệu, chỉ đổi host và partner_id sang sim: redirect_uri để nguyên, không mã hóa, như ví dụ.
        String link = ShopeeDocFixtures.AUTH_LINK_EXAMPLE
                .replace("https://open.shopee.com/auth", apiBase + "/auth")
                .replace("partner_id=10090", "partner_id=" + app.partnerId());

        Response response = get(link);

        assertThat(response.status()).isEqualTo(200);
        assertThat(response.headers().firstValue("Content-Type").orElseThrow()).startsWith("text/html");
        assertThat(response.body()).contains("Confirm Authorization", "name=\"shop_id\"",
                "value=\"https://open.shopee.com\"");
    }

    @Test
    void SIM04_codeIsSingleUse() {
        TestApp app = createApp(null);
        long shopId = createShop();
        String code = authorize(app, shopId);

        assertThat(tokenGet(app, shopId, code).status()).isEqualTo(200);
        assertShopeeError(tokenGet(app, shopId, code), 400,
                ShopeeDocFixtures.INVALID_CODE_ERROR, ShopeeDocFixtures.INVALID_CODE_MESSAGE);
    }

    @Test
    void SIM04_codeExpiresAfterTenMinutes() {
        TestApp app = createApp(null);
        long shopId = createShop();
        String expired = authorize(app, shopId);

        clock.advance(Duration.ofMinutes(10));
        assertShopeeError(tokenGet(app, shopId, expired), 400,
                ShopeeDocFixtures.INVALID_CODE_ERROR, ShopeeDocFixtures.INVALID_CODE_MESSAGE);

        // Biên: code cấp lúc t còn dùng được tới trước t + 10 phút.
        String almost = authorize(app, shopId);
        clock.advance(Duration.ofMinutes(10).minusSeconds(1));
        assertThat(tokenGet(app, shopId, almost).status()).isEqualTo(200);
    }

    @Test
    void SIM04_codeOfAnotherShopIsRejectedWithoutConsumingIt() {
        TestApp app = createApp(null);
        long shopId = createShop();
        long otherShop = createShop();
        String code = authorize(app, shopId);

        assertShopeeError(tokenGet(app, otherShop, code), 400, "invalid_shop_id",
                "The code or shop_id is wrong, please check the code or the shop_id.");
        assertThat(tokenGet(app, shopId, code).status()).isEqualTo(200);
    }

    @Test
    void SIM04_codeOfAnotherAppIsRejected() {
        TestApp app = createApp(null);
        TestApp other = createApp(null);
        long shopId = createShop();

        assertShopeeError(tokenGet(other, shopId, authorize(app, shopId)), 400,
                ShopeeDocFixtures.INVALID_CODE_ERROR, ShopeeDocFixtures.INVALID_CODE_MESSAGE);
    }

    // Đóng điểm chưa xác minh của spec G1: Shopee chỉ kiểm domain của redirect_uri, nên đường dẫn có workspaceId
    // của seller-web dưới domain đã khai hợp lệ (docs/research/2026-11-shopee-auth.md).
    @Test
    void SIM04_redirectUriWithWorkspacePathUnderDeclaredDomainIsAccepted() {
        TestApp app = createApp("seller.test");
        long shopId = createShop();

        Response response = confirm(app, shopId, 30, REDIRECT_URI, null);

        assertThat(response.status()).isEqualTo(302);
        assertThat(response.location()).startsWith(REDIRECT_URI + "?code=");
    }

    @Test
    void SIM04_redirectUriOnAnotherDomainShowsDocumentedError() {
        TestApp app = createApp("seller.test");
        long shopId = createShop();

        Response page = get(apiBase + "/auth?partner_id=" + app.partnerId()
                + "&auth_type=seller&response_type=code&redirect_uri=" + enc("https://evil.test/callback"));
        Response confirm = confirm(app, shopId, 30, "https://evil.test/callback", null);

        assertThat(page.status()).isEqualTo(400);
        assertThat(page.body()).contains(ShopeeDocFixtures.REDIRECT_DOMAIN_MISMATCH_MESSAGE);
        assertThat(confirm.status()).isEqualTo(400);
        assertThat(confirm.body()).contains(ShopeeDocFixtures.REDIRECT_DOMAIN_MISMATCH_MESSAGE);
    }

    @Test
    void SIM04_unknownShopOrPartnerShowsErrorPage() {
        TestApp app = createApp(null);

        assertThat(confirm(app, 4_000_000_000L, 30, REDIRECT_URI, null).status()).isEqualTo(400);
        assertThat(get(apiBase + "/auth?partner_id=1&auth_type=seller&response_type=code&redirect_uri="
                + enc(REDIRECT_URI)).status()).isEqualTo(400);
    }

    // SIM-05: hạn ủy quyền tối đa 365 ngày (mặc định).
    @Test
    void SIM05_authorizationPeriodAboveMaximumIsRejected() {
        TestApp app = createApp(null);
        long shopId = createShop();

        assertThat(confirm(app, shopId, 366, REDIRECT_URI, null).status()).isEqualTo(400);
        assertThat(confirm(app, shopId, 365, REDIRECT_URI, null).status()).isEqualTo(302);
    }
}
