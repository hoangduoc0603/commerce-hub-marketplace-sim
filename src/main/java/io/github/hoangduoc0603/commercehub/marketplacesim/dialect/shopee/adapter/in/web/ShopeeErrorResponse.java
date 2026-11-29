package io.github.hoangduoc0603.commercehub.marketplacesim.dialect.shopee.adapter.in.web;

import jakarta.servlet.http.HttpServletRequest;

import org.springframework.http.ResponseEntity;

import tools.jackson.databind.PropertyNamingStrategies;
import tools.jackson.databind.annotation.JsonNaming;

import io.github.hoangduoc0603.commercehub.marketplacesim.dialect.shopee.ShopeeApiException;
import io.github.hoangduoc0603.commercehub.marketplacesim.dialect.shopee.ShopeeSettings;

// Thân lỗi như "Error Example" của tài liệu: error, message, request_id.
@JsonNaming(PropertyNamingStrategies.SnakeCaseStrategy.class)
public record ShopeeErrorResponse(String error, String message, String requestId) {

    public static ResponseEntity<ShopeeErrorResponse> of(ShopeeApiException e, ShopeeSettings settings,
            HttpServletRequest request) {
        return ResponseEntity.status(settings.httpStatus(e.error()))
                .body(new ShopeeErrorResponse(e.error().error(), e.responseMessage(), ShopeeRequestIds.of(request)));
    }
}
