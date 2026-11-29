package io.github.hoangduoc0603.commercehub.marketplacesim.dialect.shopee.adapter.in.web;

import jakarta.servlet.http.HttpServletRequest;

import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.servlet.resource.NoResourceFoundException;

import io.github.hoangduoc0603.commercehub.marketplacesim.dialect.shopee.ShopeeApiException;
import io.github.hoangduoc0603.commercehub.marketplacesim.dialect.shopee.ShopeeError;
import io.github.hoangduoc0603.commercehub.marketplacesim.dialect.shopee.ShopeeSettings;

// Đường dẫn không có handler: dưới /api/v2/ trả lỗi của Shopee ("Permission denied. This API is currently offline or the
// request path is incorrect."), chỗ khác (admin) trả Problem Details 404. Chạy trước advice Problem Details của Boot,
// vì không có handler thì advice theo package (ShopeeApiExceptionHandler) không áp dụng.
@RestControllerAdvice
@Order(Ordered.HIGHEST_PRECEDENCE)
class ShopeeUnknownPathHandler {

    private final ShopeeSettings settings;

    ShopeeUnknownPathHandler(ShopeeSettings settings) {
        this.settings = settings;
    }

    @ExceptionHandler(NoResourceFoundException.class)
    ResponseEntity<?> notFound(NoResourceFoundException e, HttpServletRequest request) {
        if (request.getRequestURI().startsWith("/api/v2/")) {
            return ShopeeErrorResponse.of(new ShopeeApiException(ShopeeError.UNKNOWN_PATH), settings, request);
        }
        return ResponseEntity.status(HttpStatus.NOT_FOUND).body(ProblemDetail.forStatus(HttpStatus.NOT_FOUND));
    }
}
