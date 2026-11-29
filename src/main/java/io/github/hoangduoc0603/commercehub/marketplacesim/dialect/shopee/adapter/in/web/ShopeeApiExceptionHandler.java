package io.github.hoangduoc0603.commercehub.marketplacesim.dialect.shopee.adapter.in.web;

import jakarta.servlet.http.HttpServletRequest;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.HttpMediaTypeNotSupportedException;
import org.springframework.web.HttpRequestMethodNotSupportedException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

import io.github.hoangduoc0603.commercehub.marketplacesim.core.application.AuthorizationException;
import io.github.hoangduoc0603.commercehub.marketplacesim.dialect.shopee.ShopeeApiException;
import io.github.hoangduoc0603.commercehub.marketplacesim.dialect.shopee.ShopeeError;
import io.github.hoangduoc0603.commercehub.marketplacesim.dialect.shopee.ShopeeSettings;
import io.github.hoangduoc0603.commercehub.marketplacesim.dialect.shopee.adapter.in.page.ShopeeAuthPageController;

// Lỗi của API Shopee theo định dạng Shopee (không phải Problem Details). Áp cho handler của API và của link ủy quyền
// cũ (/api/v2/shop/auth_partner), kể cả lỗi ném từ ShopeeApiInterceptor.
// Log một dòng INFO cho mỗi lỗi: mã lỗi và request_id, không log token, code hay sign.
@RestControllerAdvice(basePackageClasses = {ShopeeAuthController.class, ShopeeAuthPageController.class})
class ShopeeApiExceptionHandler {

    private static final Logger log = LoggerFactory.getLogger(ShopeeApiExceptionHandler.class);

    private final ShopeeSettings settings;

    ShopeeApiExceptionHandler(ShopeeSettings settings) {
        this.settings = settings;
    }

    @ExceptionHandler(ShopeeApiException.class)
    ResponseEntity<ShopeeErrorResponse> shopee(ShopeeApiException e, HttpServletRequest request) {
        return respond(e, request);
    }

    @ExceptionHandler(AuthorizationException.class)
    ResponseEntity<ShopeeErrorResponse> authorization(AuthorizationException e, HttpServletRequest request) {
        return respond(new ShopeeApiException(ShopeeError.of(e.reason())), request);
    }

    // Body không phải JSON hoặc sai kiểu (shop_id là chuỗi chữ...).
    @ExceptionHandler(HttpMessageNotReadableException.class)
    ResponseEntity<ShopeeErrorResponse> unreadable(HttpMessageNotReadableException e, HttpServletRequest request) {
        return respond(ShopeeApiException.wrongParameters("request body is not valid JSON of the expected types"),
                request);
    }

    // Tài liệu: "Open API only provides two request methods: GET and POST"; gọi sai method coi như sai đường dẫn.
    @ExceptionHandler({HttpRequestMethodNotSupportedException.class, HttpMediaTypeNotSupportedException.class})
    ResponseEntity<ShopeeErrorResponse> wrongMethod(Exception e, HttpServletRequest request) {
        return respond(new ShopeeApiException(ShopeeError.UNKNOWN_PATH), request);
    }

    @ExceptionHandler(Exception.class)
    ResponseEntity<ShopeeErrorResponse> unexpected(Exception e, HttpServletRequest request) {
        log.error("shopee api failed: path={} request_id={}", request.getRequestURI(), ShopeeRequestIds.of(request), e);
        return ShopeeErrorResponse.of(new ShopeeApiException(ShopeeError.SERVER), settings, request);
    }

    private ResponseEntity<ShopeeErrorResponse> respond(ShopeeApiException e, HttpServletRequest request) {
        log.info("shopee api rejected: path={} error={} request_id={}", request.getRequestURI(), e.error().error(),
                ShopeeRequestIds.of(request));
        return ShopeeErrorResponse.of(e, settings, request);
    }
}
