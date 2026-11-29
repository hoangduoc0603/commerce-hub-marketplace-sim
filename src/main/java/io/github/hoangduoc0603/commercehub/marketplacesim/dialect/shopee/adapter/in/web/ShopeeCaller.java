package io.github.hoangduoc0603.commercehub.marketplacesim.dialect.shopee.adapter.in.web;

import io.github.hoangduoc0603.commercehub.marketplacesim.core.application.AuthorizationService.ShopAccess;
import io.github.hoangduoc0603.commercehub.marketplacesim.core.domain.App;

// Bên gọi đã qua kiểm tra chung: App đã xác thực bằng chữ ký; shopAccess chỉ có với Shop API.
public record ShopeeCaller(App app, ShopAccess shopAccess) {

    // Hằng số biên dịch (annotation @RequestAttribute cần), không dùng getName().
    public static final String ATTRIBUTE = "marketplacesim.shopee.caller";
}
