package io.github.hoangduoc0603.commercehub.marketplacesim.dialect.shopee.adapter.in.web;

import jakarta.servlet.http.HttpServletRequest;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestAttribute;
import org.springframework.web.bind.annotation.RestController;

import tools.jackson.databind.PropertyNamingStrategies;
import tools.jackson.databind.annotation.JsonNaming;

import io.github.hoangduoc0603.commercehub.marketplacesim.core.application.AuthorizationService.ShopAccess;

// v2.shop.get_shop_info: Shop API nhỏ nhất, dùng để kiểm access token (SIM-05) và cho connector đọc tên Shop, hạn ủy
// quyền. Chỉ các trường lõi; trường SIP, CBSC, Mart/Outlet trả giá trị của shop nội địa thường.
// Nguồn: https://open.shopee.com/documents/v2/v2.shop.get_shop_info?module=92&type=1 (Update Log 2026-05-19).
@RestController
class ShopeeShopController {

    @JsonNaming(PropertyNamingStrategies.SnakeCaseStrategy.class)
    record ShopInfoResponse(String error, String message, String requestId, long authTime, long expireTime,
            String shopName, String region, String status, boolean isCb, boolean isSip, boolean isUpgradedCbsc,
            boolean isMainShop, boolean isDirectShop) {
    }

    @GetMapping("/api/v2/shop/get_shop_info")
    @ShopeeApi(ShopeeApi.Type.SHOP)
    ShopInfoResponse getShopInfo(@RequestAttribute(ShopeeCaller.ATTRIBUTE) ShopeeCaller caller,
            HttpServletRequest request) {
        ShopAccess access = caller.shopAccess();
        return new ShopInfoResponse("", "", ShopeeRequestIds.of(request),
                access.authorization().authTime().getEpochSecond(),
                access.authorization().expireTime().getEpochSecond(),
                access.shop().name(), access.shop().region(), access.shop().status(),
                false, false, false, false, false);
    }
}
