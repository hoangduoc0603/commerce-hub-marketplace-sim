package io.github.hoangduoc0603.commercehub.marketplacesim.dialect.shopee.adapter.in.web;

import java.time.Clock;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import org.springframework.stereotype.Component;
import org.springframework.web.method.HandlerMethod;
import org.springframework.web.servlet.HandlerInterceptor;

import io.github.hoangduoc0603.commercehub.marketplacesim.core.application.AuthorizationException;
import io.github.hoangduoc0603.commercehub.marketplacesim.core.application.AuthorizationService;
import io.github.hoangduoc0603.commercehub.marketplacesim.core.application.CatalogService;
import io.github.hoangduoc0603.commercehub.marketplacesim.core.domain.App;
import io.github.hoangduoc0603.commercehub.marketplacesim.dialect.shopee.ShopeeApiException;
import io.github.hoangduoc0603.commercehub.marketplacesim.dialect.shopee.ShopeeError;
import io.github.hoangduoc0603.commercehub.marketplacesim.dialect.shopee.ShopeeSettings;
import io.github.hoangduoc0603.commercehub.marketplacesim.dialect.shopee.ShopeeSigner;

// Kiểm tham số chung của mọi API Shopee (SIM-01, SIM-06): có và đúng kiểu, App tồn tại, timestamp trong 5 phút, chữ ký
// đúng, rồi với Shop API là access token còn hiệu lực cho đúng App × Shop.
// Thứ tự kiểm khi request sai nhiều chỗ cùng lúc: tài liệu không nói, sim chọn rẻ trước đắt sau. Cố ý không đưa thành
// giả định AS-xx cấu hình được: chỉ thấy khi một request sai từ hai chỗ trở lên, và adapter đúng không dựa vào việc
// lỗi nào báo trước.
@Component
class ShopeeApiInterceptor implements HandlerInterceptor {

    private static final long UINT32_MAX = 4294967295L;

    private final CatalogService catalog;
    private final AuthorizationService authorization;
    private final ShopeeSettings settings;
    private final Clock clock;

    ShopeeApiInterceptor(CatalogService catalog, AuthorizationService authorization, ShopeeSettings settings,
            Clock clock) {
        this.catalog = catalog;
        this.authorization = authorization;
        this.settings = settings;
        this.clock = clock;
    }

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) {
        if (!(handler instanceof HandlerMethod method) || !method.hasMethodAnnotation(ShopeeApi.class)) {
            return true;
        }
        ShopeeApi.Type type = method.getMethodAnnotation(ShopeeApi.class).value();

        String partnerIdParam = request.getParameter("partner_id");
        if (partnerIdParam == null) {
            throw new ShopeeApiException(ShopeeError.NO_PARTNER_ID);
        }
        long partnerId = parseUint32(partnerIdParam, ShopeeError.PARTNER_ID_INVALID);
        String timestampParam = request.getParameter("timestamp");
        if (timestampParam == null) {
            throw new ShopeeApiException(ShopeeError.NO_TIMESTAMP);
        }
        long timestamp = parseUint32(timestampParam, ShopeeError.TIMESTAMP_INVALID);
        String sign = request.getParameter("sign");
        if (sign == null) {
            throw new ShopeeApiException(ShopeeError.NO_SIGN);
        }
        String accessToken = null;
        long shopId = 0;
        if (type == ShopeeApi.Type.SHOP) {
            accessToken = request.getParameter("access_token");
            if (accessToken == null) {
                throw new ShopeeApiException(ShopeeError.NO_ACCESS_TOKEN);
            }
            String shopIdParam = request.getParameter("shop_id");
            if (shopIdParam == null) {
                throw new ShopeeApiException(ShopeeError.NO_SHOP_ID);
            }
            shopId = parseUint32(shopIdParam, ShopeeError.SHOP_ID_INVALID);
        }

        App app = catalog.findApp(partnerId).orElseThrow(() -> new ShopeeApiException(ShopeeError.PARTNER_UNKNOWN));

        // SIM-06: cũ quá 5 phút thì từ chối ("Each API request needs to be requested within 5 minutes of a timestamp").
        // Chiều tương lai tài liệu không nói: AS-13, mặc định cũng 5 phút.
        // So theo giây nguyên như timestamp: so Instant có phần lẻ giây thì đúng 300 giây thành 300,x và bị từ chối.
        long ageSeconds = clock.instant().getEpochSecond() - timestamp;
        long tolerance = ageSeconds >= 0
                ? settings.timestampTolerance().toSeconds()
                : settings.futureTimestampTolerance().toSeconds();
        if (Math.abs(ageSeconds) > tolerance) {
            throw new ShopeeApiException(ShopeeError.TIMESTAMP_EXPIRED);
        }

        // Đường dẫn ký là path không có host và query, đúng chuỗi client gửi (không decode).
        String path = request.getRequestURI();
        String baseString = type == ShopeeApi.Type.SHOP
                ? ShopeeSigner.shopBaseString(partnerId, path, timestamp, accessToken, shopId)
                : ShopeeSigner.publicBaseString(partnerId, path, timestamp);
        if (!ShopeeSigner.matches(app.partnerKey(), baseString, sign)) {
            throw new ShopeeApiException(ShopeeError.WRONG_SIGN);
        }

        AuthorizationService.ShopAccess shopAccess = null;
        if (type == ShopeeApi.Type.SHOP) {
            try {
                shopAccess = authorization.checkAccess(partnerId, shopId, accessToken);
            } catch (AuthorizationException e) {
                throw new ShopeeApiException(ShopeeError.of(e.reason()));
            }
        }
        request.setAttribute(ShopeeCaller.ATTRIBUTE, new ShopeeCaller(app, shopAccess));
        return true;
    }

    // Số nguyên 0..4294967295 như thông báo lỗi của tài liệu ("should be an integer between 0 and 4294967295").
    private static long parseUint32(String value, ShopeeError invalid) {
        try {
            long parsed = Long.parseLong(value);
            if (parsed < 0 || parsed > UINT32_MAX) {
                throw new ShopeeApiException(invalid);
            }
            return parsed;
        } catch (NumberFormatException e) {
            throw new ShopeeApiException(invalid);
        }
    }
}
