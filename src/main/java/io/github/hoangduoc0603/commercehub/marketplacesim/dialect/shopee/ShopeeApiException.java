package io.github.hoangduoc0603.commercehub.marketplacesim.dialect.shopee;

public class ShopeeApiException extends RuntimeException {

    private final ShopeeError error;
    private final String responseMessage;

    public ShopeeApiException(ShopeeError error) {
        this(error, error.message());
    }

    private ShopeeApiException(ShopeeError error, String responseMessage) {
        super(error.error() + ": " + responseMessage);
        this.error = error;
        this.responseMessage = responseMessage;
    }

    // "Wrong parameters, detail: {msg}." của tài liệu.
    public static ShopeeApiException wrongParameters(String detail) {
        return new ShopeeApiException(ShopeeError.WRONG_PARAMETERS, ShopeeError.WRONG_PARAMETERS.message().formatted(detail));
    }

    public ShopeeError error() {
        return error;
    }

    public String responseMessage() {
        return responseMessage;
    }
}
