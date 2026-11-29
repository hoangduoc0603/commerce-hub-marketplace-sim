package io.github.hoangduoc0603.commercehub.marketplacesim.dialect.shopee;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

// SIM-06: cách ký của Shopee. Base string lấy nguyên văn ví dụ của tài liệu (ShopeeDocFixtures.SIGNING_*).
// Giá trị HMAC là vector tự tính bằng Python (hmac.new(key, base, hashlib.sha256).hexdigest(), chạy 2026-11-29),
// độc lập với code Java: tài liệu có ví dụ sign=56f31d01... nhưng không cho partner key, nên không kiểm lại được.
// Partner key là khóa mẫu trong PHP demo của trang "Authorization and Authentication".
class ShopeeSignerTests {

    private static final String DOC_PARTNER_KEY = "57615053704d6470644f554a78656d50484143644964436a5568777544524579";

    @Test
    void SIM06_shopApiBaseStringMatchesDocumentedExample() {
        assertThat(ShopeeSigner.shopBaseString(2001887L, "/api/v2/shop/get_shop_info", 1655714431L,
                "59777174636562737266615546704c6d", 14701711L))
                .isEqualTo(ShopeeDocFixtures.SIGNING_SHOP_BASE_STRING);
    }

    @Test
    void SIM06_publicApiBaseStringMatchesDocumentedExample() {
        assertThat(ShopeeSigner.publicBaseString(2001887L, "/api/v2/public/get_shops_by_partner", 1655714431L))
                .isEqualTo(ShopeeDocFixtures.SIGNING_PUBLIC_BASE_STRING);
    }

    @Test
    void SIM06_signIsLowercaseHexHmacSha256WithPartnerKey() {
        assertThat(ShopeeSigner.sign(DOC_PARTNER_KEY, ShopeeDocFixtures.SIGNING_SHOP_BASE_STRING))
                .isEqualTo("b914bea03c13799deb036bb9d10e689f5a6bade160c44af568646f1ef7d796c1");
        assertThat(ShopeeSigner.sign(DOC_PARTNER_KEY, ShopeeDocFixtures.SIGNING_PUBLIC_BASE_STRING))
                .isEqualTo("60ab8c4a535009ab33b8a0029ee18a667ef6eaeb16481ed3d573a5059122d4df");
        assertThat(ShopeeSigner.sign(DOC_PARTNER_KEY, "2001887/api/v2/auth/token/get1655714431"))
                .isEqualTo("a04e209270a2b5ad27d10a237a3f4ba9715aa3f109de7c4d52973a17ddd932ee");
    }

    @Test
    void SIM06_matchesAcceptsOnlyTheExactLowercaseSign() {
        String base = ShopeeDocFixtures.SIGNING_PUBLIC_BASE_STRING;
        String good = "60ab8c4a535009ab33b8a0029ee18a667ef6eaeb16481ed3d573a5059122d4df";

        assertThat(ShopeeSigner.matches(DOC_PARTNER_KEY, base, good)).isTrue();
        // Tài liệu: "The hexadecimal all-lowercase hash value is the authentication signature."
        assertThat(ShopeeSigner.matches(DOC_PARTNER_KEY, base, good.toUpperCase())).isFalse();
        assertThat(ShopeeSigner.matches(DOC_PARTNER_KEY, base, good.substring(1))).isFalse();
        assertThat(ShopeeSigner.matches("other-key", base, good)).isFalse();
    }
}
