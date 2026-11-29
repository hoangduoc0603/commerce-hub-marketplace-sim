package io.github.hoangduoc0603.commercehub.marketplacesim.dialect.shopee.adapter.in.web;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

// Loại API của Shopee theo tham số chung (https://open.shopee.com/developer-guide/16, "Types of Open API").
// ShopeeApiInterceptor kiểm tham số chung, timestamp, chữ ký (và access token với SHOP) trước khi vào handler.
@Target(ElementType.METHOD)
@Retention(RetentionPolicy.RUNTIME)
public @interface ShopeeApi {

    Type value();

    enum Type {
        // partner_id, timestamp, sign.
        PUBLIC,
        // partner_id, timestamp, sign, access_token, shop_id.
        SHOP
    }
}
