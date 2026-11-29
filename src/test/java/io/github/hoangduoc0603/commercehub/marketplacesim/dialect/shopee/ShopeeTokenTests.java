package io.github.hoangduoc0603.commercehub.marketplacesim.dialect.shopee;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

import org.junit.jupiter.api.Test;

import io.github.hoangduoc0603.commercehub.marketplacesim.SimTestSupport;
import tools.jackson.databind.JsonNode;

// SIM-05: access token 4 giờ; refresh token 30 ngày, xoay vòng (dùng một lần); access token cũ còn hiệu lực 5 phút sau
// refresh; ủy quyền có hạn. Kèm admin "hết hạn ngay" (story 102).
class ShopeeTokenTests extends SimTestSupport {

    @Test
    void SIM05_accessTokenIsValidForFourHours() {
        Connected c = connect();

        clock.advance(Duration.ofHours(4).minusSeconds(1));
        assertThat(shopGet(c.app(), GET_SHOP_INFO, c.shopId(), c.tokens().accessToken()).status()).isEqualTo(200);

        clock.advance(Duration.ofSeconds(1));
        assertInvalidAccessToken(shopGet(c.app(), GET_SHOP_INFO, c.shopId(), c.tokens().accessToken()));
    }

    @Test
    void SIM05_refreshRotatesAndTheUsedRefreshTokenIsRejected() {
        Connected c = connect();

        Response first = refresh(c.app(), c.shopId(), c.tokens().refreshToken());
        assertThat(first.status()).isEqualTo(200);
        Tokens rotated = tokens(first);
        assertThat(rotated.refreshToken()).isNotEqualTo(c.tokens().refreshToken());
        assertThat(rotated.accessToken()).isNotEqualTo(c.tokens().accessToken());

        // Lỗi đúng "Error Example" của trang refresh_access_token (ShopeeDocFixtures).
        JsonNode documented = json.readTree(ShopeeDocFixtures.REFRESH_ACCESS_TOKEN_ERROR_EXAMPLE);
        assertShopeeError(refresh(c.app(), c.shopId(), c.tokens().refreshToken()), 403,
                documented.get("error").asString(), documented.get("message").asString());

        // Refresh token mới dùng được, đúng một lần.
        assertThat(refresh(c.app(), c.shopId(), rotated.refreshToken()).status()).isEqualTo(200);
    }

    @Test
    void SIM05_previousAccessTokenStaysValidForFiveMinutesAfterRefresh() {
        Connected c = connect();
        Tokens rotated = tokens(refresh(c.app(), c.shopId(), c.tokens().refreshToken()));

        clock.advance(Duration.ofMinutes(5).minusSeconds(1));
        assertThat(shopGet(c.app(), GET_SHOP_INFO, c.shopId(), c.tokens().accessToken()).status()).isEqualTo(200);

        clock.advance(Duration.ofSeconds(1));
        assertInvalidAccessToken(shopGet(c.app(), GET_SHOP_INFO, c.shopId(), c.tokens().accessToken()));
        assertThat(shopGet(c.app(), GET_SHOP_INFO, c.shopId(), rotated.accessToken()).status()).isEqualTo(200);
    }

    @Test
    void SIM05_refreshTokenExpiresAfterThirtyDays() {
        Connected c = connect();
        Connected d = connect();

        clock.advance(Duration.ofDays(30).minusSeconds(1));
        assertThat(refresh(d.app(), d.shopId(), d.tokens().refreshToken()).status()).isEqualTo(200);

        clock.advance(Duration.ofSeconds(1));
        assertShopeeError(refresh(c.app(), c.shopId(), c.tokens().refreshToken()), 403,
                ShopeeDocFixtures.REFRESH_TOKEN_EXPIRED_ERROR, ShopeeDocFixtures.REFRESH_TOKEN_EXPIRED_MESSAGE);
    }

    // Bẫy concurrency của BR-10: hai pod connector cùng refresh một Shop. Đúng một request thắng; request kia nhận lỗi
    // như dùng lại refresh token cũ.
    @Test
    void SIM05_concurrentRefreshWithTheSameTokenOnlyOneSucceeds() throws Exception {
        Connected c = connect();
        int parallel = 4;
        CountDownLatch start = new CountDownLatch(1);
        Callable<Response> call = () -> {
            start.await();
            return refresh(c.app(), c.shopId(), c.tokens().refreshToken());
        };
        try (var executor = Executors.newVirtualThreadPerTaskExecutor()) {
            List<Future<Response>> futures = java.util.stream.IntStream.range(0, parallel)
                    .mapToObj(i -> executor.submit(call)).toList();
            start.countDown();
            List<Response> responses = futures.stream().map(f -> {
                try {
                    return f.get();
                } catch (Exception e) {
                    throw new IllegalStateException(e);
                }
            }).toList();

            assertThat(responses).filteredOn(r -> r.status() == 200).hasSize(1);
            assertThat(responses).filteredOn(r -> r.status() != 200)
                    .hasSize(parallel - 1)
                    .allSatisfy(r -> assertShopeeError(r, 403, "error_auth", "Invalid refresh_token."));
        }
    }

    @Test
    void SIM05_refreshTokenOfAnotherShopIsRejected() {
        Connected c = connect();
        Connected other = connect();

        assertShopeeError(refresh(c.app(), other.shopId(), c.tokens().refreshToken()), 403,
                "error_shop_refresh_token", "Your refresh token is error ,please check refresh token or shopid.");
    }

    @Test
    void SIM05_authorizationExpiresAtTheChosenPeriod() {
        TestApp app = createApp(null);
        long shopId = createShop();
        Tokens tokens = tokens(tokenGet(app, shopId, authorize(app, shopId, 7)));

        JsonNode info = shopGet(app, GET_SHOP_INFO, shopId, tokens.accessToken()).json();
        assertThat(info.get("expire_time").asLong() - info.get("auth_time").asLong())
                .isEqualTo(Duration.ofDays(7).toSeconds());

        // Refresh đều đặn trong 7 ngày vẫn được; tới hạn ủy quyền thì không.
        for (int day = 0; day < 6; day++) {
            clock.advance(Duration.ofDays(1));
            tokens = tokens(refresh(app, shopId, tokens.refreshToken()));
        }
        clock.advance(Duration.ofDays(1));
        assertShopeeError(refresh(app, shopId, tokens.refreshToken()), 403,
                ShopeeDocFixtures.SHOP_ACCESS_EXPIRED_ERROR, ShopeeDocFixtures.SHOP_ACCESS_EXPIRED_MESSAGE);
        assertInvalidAccessToken(shopGet(app, GET_SHOP_INFO, shopId, tokens.accessToken()));
    }

    // "Re-authorization will refresh both the refresh_token and access_token".
    @Test
    void SIM05_reauthorizationReplacesBothTokens() {
        Connected c = connect();

        Tokens again = tokens(tokenGet(c.app(), c.shopId(), authorize(c.app(), c.shopId())));

        assertShopeeError(refresh(c.app(), c.shopId(), c.tokens().refreshToken()), 403,
                "error_auth", "Invalid refresh_token.");
        assertThat(refresh(c.app(), c.shopId(), again.refreshToken()).status()).isEqualTo(200);
    }

    @Test
    void SIM05_adminExpiresAccessTokenNow() {
        Connected c = connect();

        expireNow(c, "ACCESS_TOKEN");

        assertInvalidAccessToken(shopGet(c.app(), GET_SHOP_INFO, c.shopId(), c.tokens().accessToken()));
        // Refresh vẫn cứu được: kịch bản "access token hết hạn giữa chừng" của connector.
        Tokens rotated = tokens(refresh(c.app(), c.shopId(), c.tokens().refreshToken()));
        assertThat(shopGet(c.app(), GET_SHOP_INFO, c.shopId(), rotated.accessToken()).status()).isEqualTo(200);
    }

    @Test
    void SIM05_adminExpiresRefreshTokenNow() {
        Connected c = connect();

        expireNow(c, "REFRESH_TOKEN");

        assertShopeeError(refresh(c.app(), c.shopId(), c.tokens().refreshToken()), 403,
                ShopeeDocFixtures.REFRESH_TOKEN_EXPIRED_ERROR, ShopeeDocFixtures.REFRESH_TOKEN_EXPIRED_MESSAGE);
    }

    @Test
    void SIM05_adminExpiresAuthorizationNow() {
        Connected c = connect();

        expireNow(c, "AUTHORIZATION");

        assertInvalidAccessToken(shopGet(c.app(), GET_SHOP_INFO, c.shopId(), c.tokens().accessToken()));
        assertShopeeError(refresh(c.app(), c.shopId(), c.tokens().refreshToken()), 403,
                ShopeeDocFixtures.SHOP_ACCESS_EXPIRED_ERROR, ShopeeDocFixtures.SHOP_ACCESS_EXPIRED_MESSAGE);
    }

    @Test
    void SIM05_adminExpireOnUnlinkedShopReturnsNotFound() {
        TestApp app = createApp(null);
        long shopId = createShop();

        Response response = adminPost("/admin/apps/" + app.partnerId() + "/shops/" + shopId + "/expire",
                Map.of("target", "ACCESS_TOKEN"));

        assertThat(response.status()).isEqualTo(404);
        assertThat(response.headers().firstValue("Content-Type").orElseThrow()).startsWith("application/problem+json");
    }

    private void expireNow(Connected c, String target) {
        Response response = adminPost("/admin/apps/" + c.app().partnerId() + "/shops/" + c.shopId() + "/expire",
                Map.of("target", target));
        assertThat(response.status()).as(response.body()).isEqualTo(204);
    }

    private static void assertInvalidAccessToken(Response response) {
        assertShopeeError(response, 403, "invalid_acceess_token", "Invalid access_token, please have a check.");
    }
}
