package io.github.hoangduoc0603.commercehub.marketplacesim.dialect.shopee.adapter.in.web;

import java.util.List;

import jakarta.servlet.http.HttpServletRequest;

import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestAttribute;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

import com.fasterxml.jackson.annotation.JsonInclude;
import tools.jackson.databind.PropertyNamingStrategies;
import tools.jackson.databind.annotation.JsonNaming;

import io.github.hoangduoc0603.commercehub.marketplacesim.core.application.AuthorizationService;
import io.github.hoangduoc0603.commercehub.marketplacesim.core.application.AuthorizationService.IssuedTokens;
import io.github.hoangduoc0603.commercehub.marketplacesim.dialect.shopee.ShopeeApiException;
import io.github.hoangduoc0603.commercehub.marketplacesim.dialect.shopee.ShopeeProperties.ExpireInFormat;
import io.github.hoangduoc0603.commercehub.marketplacesim.dialect.shopee.ShopeeSettings;

// GetAccessToken và RefreshAccessToken (SIM-04, SIM-05). Public API: ký bằng partner_id + path + timestamp.
// Nguồn: https://open.shopee.com/developer-guide/20 (Last Updated 2026-07-24), trang API reference
// v2.public.get_access_token và v2.public.refresh_access_token (Update Log 2026-07-13), tra 2026-11-29.
@RestController
class ShopeeAuthController {

    private final AuthorizationService authorization;
    private final ShopeeSettings settings;

    ShopeeAuthController(AuthorizationService authorization, ShopeeSettings settings) {
        this.authorization = authorization;
        this.settings = settings;
    }

    @JsonNaming(PropertyNamingStrategies.SnakeCaseStrategy.class)
    record TokenGetRequest(String code, Long partnerId, Long shopId, Long mainAccountId) {
    }

    // Thứ tự khóa như "Response Example" của tài liệu. shop_id_list: hướng dẫn ghi chỉ trả khi gọi bằng
    // main_account_id, nhưng ví dụ của API reference có nó khi không có main_account_id; sim trả luôn với một phần tử
    // (thừa một khóa không làm hỏng adapter, thiếu thì có thể), tắt được qua AS-13.
    @JsonNaming(PropertyNamingStrategies.SnakeCaseStrategy.class)
    record TokenGetResponse(String error, String message, String requestId,
            @JsonInclude(JsonInclude.Include.NON_NULL) List<Long> shopIdList,
            String accessToken, String refreshToken, long expireIn) {
    }

    @PostMapping("/api/v2/auth/token/get")
    @ShopeeApi(ShopeeApi.Type.PUBLIC)
    TokenGetResponse tokenGet(@RequestBody TokenGetRequest body,
            @RequestAttribute(ShopeeCaller.ATTRIBUTE) ShopeeCaller caller, HttpServletRequest request) {
        if (body.code() == null || body.code().isBlank()) {
            throw ShopeeApiException.wrongParameters("code is required");
        }
        requirePartnerIdMatches(body.partnerId(), caller);
        if (body.mainAccountId() != null) {
            // Main account (nhà bán nhiều shop) không thuộc phạm vi sim G1.
            throw ShopeeApiException.wrongParameters("main_account_id is not supported");
        }
        if (body.shopId() == null) {
            throw ShopeeApiException.wrongParameters("shop_id is required");
        }
        IssuedTokens tokens = authorization.exchangeCode(settings.tokenPolicy(), caller.app().partnerId(),
                body.shopId(), body.code());
        List<Long> shopIdList = settings.tokenGetShopIdList() ? List.of(body.shopId()) : null;
        return new TokenGetResponse("", "", ShopeeRequestIds.of(request), shopIdList,
                tokens.accessToken(), tokens.refreshToken(), expireIn(tokens));
    }

    @JsonNaming(PropertyNamingStrategies.SnakeCaseStrategy.class)
    record RefreshRequest(String refreshToken, Long partnerId, Long shopId, Long merchantId) {
    }

    @JsonNaming(PropertyNamingStrategies.SnakeCaseStrategy.class)
    record RefreshResponse(String error, String message, String requestId, long partnerId, long shopId,
            String accessToken, String refreshToken, long expireIn) {
    }

    @PostMapping("/api/v2/auth/access_token/get")
    @ShopeeApi(ShopeeApi.Type.PUBLIC)
    RefreshResponse refresh(@RequestBody RefreshRequest body,
            @RequestAttribute(ShopeeCaller.ATTRIBUTE) ShopeeCaller caller, HttpServletRequest request) {
        if (body.refreshToken() == null || body.refreshToken().isBlank()) {
            throw ShopeeApiException.wrongParameters("refresh_token is required");
        }
        requirePartnerIdMatches(body.partnerId(), caller);
        if (body.merchantId() != null) {
            throw ShopeeApiException.wrongParameters("merchant_id is not supported");
        }
        if (body.shopId() == null) {
            throw ShopeeApiException.wrongParameters("shop_id is required");
        }
        long partnerId = caller.app().partnerId();
        IssuedTokens tokens = authorization.refresh(settings.tokenPolicy(), partnerId, body.shopId(),
                body.refreshToken());
        return new RefreshResponse("", "", ShopeeRequestIds.of(request), partnerId, body.shopId(),
                tokens.accessToken(), tokens.refreshToken(), expireIn(tokens));
    }

    // partner_id nằm cả ở query (đã ký) lẫn body ("This partner_id is put into the request body").
    private static void requirePartnerIdMatches(Long bodyPartnerId, ShopeeCaller caller) {
        if (bodyPartnerId == null) {
            throw ShopeeApiException.wrongParameters("partner_id is required");
        }
        if (bodyPartnerId != caller.app().partnerId()) {
            throw ShopeeApiException.wrongParameters("partner_id in body does not match partner_id in query");
        }
    }

    // AS-11.
    private long expireIn(IssuedTokens tokens) {
        if (settings.expireInFormat() == ExpireInFormat.UNIX_TIMESTAMP) {
            return tokens.accessTokenExpiresAt().getEpochSecond();
        }
        return settings.accessTokenTtl().toSeconds();
    }
}
