package io.github.hoangduoc0603.commercehub.marketplacesim.core.application;

// Lý do một thao tác ủy quyền hoặc token bị từ chối, theo ngôn ngữ của lõi. Phương ngữ đổi thành mã lỗi của sàn
// (Shopee: ShopeeError), nên lõi không biết chuỗi "invalid_acceess_token" hay "error_auth".
public class AuthorizationException extends RuntimeException {

    public enum Reason {
        PARTNER_UNKNOWN,
        SHOP_UNKNOWN,
        PERIOD_OUT_OF_RANGE,
        CODE_INVALID,
        CODE_SHOP_MISMATCH,
        REFRESH_TOKEN_INVALID,
        REFRESH_TOKEN_EXPIRED,
        REFRESH_TOKEN_SHOP_MISMATCH,
        AUTHORIZATION_EXPIRED,
        NOT_LINKED,
        ACCESS_TOKEN_INVALID
    }

    private final Reason reason;

    public AuthorizationException(Reason reason) {
        super(reason.name());
        this.reason = reason;
    }

    public Reason reason() {
        return reason;
    }
}
