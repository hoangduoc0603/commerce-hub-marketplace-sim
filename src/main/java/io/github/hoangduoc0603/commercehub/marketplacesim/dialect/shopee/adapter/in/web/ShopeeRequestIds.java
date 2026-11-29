package io.github.hoangduoc0603.commercehub.marketplacesim.dialect.shopee.adapter.in.web;

import jakarta.servlet.http.HttpServletRequest;

import io.github.hoangduoc0603.commercehub.marketplacesim.core.domain.RandomTokens;

// request_id của Shopee: "Each API request has a unique request ID", có trong mọi response kể cả lỗi.
public final class ShopeeRequestIds {

    private static final String ATTRIBUTE = ShopeeRequestIds.class.getName();

    private ShopeeRequestIds() {
    }

    public static String of(HttpServletRequest request) {
        Object existing = request.getAttribute(ATTRIBUTE);
        if (existing instanceof String id) {
            return id;
        }
        String id = RandomTokens.token();
        request.setAttribute(ATTRIBUTE, id);
        return id;
    }
}
