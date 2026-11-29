package io.github.hoangduoc0603.commercehub.marketplacesim.dialect.shopee;

import io.github.hoangduoc0603.commercehub.marketplacesim.core.application.AuthorizationException;

// Lỗi của API Shopee mà sim trả: mã "error" và "message" chép nguyên văn từ bảng mã lỗi trong tài liệu (tra
// 2026-11-29, nguồn từng nhóm ghi bên dưới; fixture trong test ShopeeDocFixtures). Trường hợp nào ứng với mã nào khi
// tài liệu không nói rõ là giả định AS-12.
public enum ShopeeError {

    // Common Error Codes (trang API reference, ví dụ v2.shop.get_shop_info).
    NO_PARTNER_ID("error_param", "There is no partner_id in query."),
    PARTNER_ID_INVALID("error_param", "Partner_id is invalid, should be an integer between 0 and 4294967295."),
    PARTNER_UNKNOWN("error_auth", "partner_id is invalid"),
    NO_TIMESTAMP("error_param", "no timestamp"),
    TIMESTAMP_INVALID("error_param", "Timestamp is invalid, should be an integer between 0 and 4294967295."),
    TIMESTAMP_EXPIRED("error_param", "Timestamp is expired."),
    NO_SIGN("error_param", "There is no sign in query."),
    WRONG_SIGN("error_sign", "Wrong sign."),
    NO_ACCESS_TOKEN("error_param", "There is no access_token in query."),
    NO_SHOP_ID("error_param", "There is no shop_id in query."),
    SHOP_ID_INVALID("error_param", "shop_id is invalid, should be an integer between 0 and 4294967295."),
    // "acceess" ba chữ e: đúng chính tả của tài liệu.
    INVALID_ACCESS_TOKEN("invalid_acceess_token", "Invalid access_token, please have a check."),
    PARTNER_SHOP_NOT_LINKED("error_auth", "Invalid partner_id or shopid."),
    UNKNOWN_PATH("error_param",
            "Permission denied. This API is currently offline or the request path is incorrect."),

    // Business Error Codes của v2.public.get_access_token.
    WRONG_PARAMETERS("error_param", "Wrong parameters, detail: %s."),
    INVALID_CODE("invalid_code", "The code is expired or used or invalid, please check the code."),
    INVALID_SHOP_ID("invalid_shop_id", "The code or shop_id is wrong, please check the code or the shop_id."),
    SERVER("error_server", "Something wrong. Please try later."),

    // v2.public.refresh_access_token: "Error Example" và Business Error Codes.
    INVALID_REFRESH_TOKEN("error_auth", "Invalid refresh_token."),
    REFRESH_TOKEN_EXPIRED("refresh_token_expired", "Your refresh_token expired."),
    REFRESH_TOKEN_SHOP_MISMATCH("error_shop_refresh_token",
            "Your refresh token is error ,please check refresh token or shopid."),
    SHOP_ACCESS_EXPIRED("shop_access_expired", "Your access to shop has expired.");

    private final String error;
    private final String message;

    ShopeeError(String error, String message) {
        this.error = error;
        this.message = message;
    }

    // Lý do của lõi → mã lỗi Shopee. Ánh xạ nào tài liệu không nói rõ là giả định AS-12.
    public static ShopeeError of(AuthorizationException.Reason reason) {
        return switch (reason) {
            case PARTNER_UNKNOWN -> PARTNER_UNKNOWN;
            case SHOP_UNKNOWN, NOT_LINKED -> PARTNER_SHOP_NOT_LINKED;
            case CODE_INVALID -> INVALID_CODE;
            case CODE_SHOP_MISMATCH -> INVALID_SHOP_ID;
            case REFRESH_TOKEN_INVALID -> INVALID_REFRESH_TOKEN;
            case REFRESH_TOKEN_EXPIRED -> REFRESH_TOKEN_EXPIRED;
            case REFRESH_TOKEN_SHOP_MISMATCH -> REFRESH_TOKEN_SHOP_MISMATCH;
            case AUTHORIZATION_EXPIRED -> SHOP_ACCESS_EXPIRED;
            case ACCESS_TOKEN_INVALID -> INVALID_ACCESS_TOKEN;
            // Chỉ trang ủy quyền gây ra, và trang tự hiển thị lỗi; tới đây là lỗi của sim.
            case PERIOD_OUT_OF_RANGE -> SERVER;
        };
    }

    public String error() {
        return error;
    }

    public String message() {
        return message;
    }
}
