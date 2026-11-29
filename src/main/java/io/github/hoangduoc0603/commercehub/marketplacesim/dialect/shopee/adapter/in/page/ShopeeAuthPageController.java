package io.github.hoangduoc0603.commercehub.marketplacesim.dialect.shopee.adapter.in.page;

import java.net.URI;
import java.net.URISyntaxException;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.List;
import java.util.Optional;

import org.springframework.http.CacheControl;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.util.HtmlUtils;
import org.springframework.web.util.UriComponentsBuilder;
import org.springframework.web.util.UriUtils;

import io.github.hoangduoc0603.commercehub.marketplacesim.core.application.AuthorizationException;
import io.github.hoangduoc0603.commercehub.marketplacesim.core.application.AuthorizationService;
import io.github.hoangduoc0603.commercehub.marketplacesim.core.application.CatalogService;
import io.github.hoangduoc0603.commercehub.marketplacesim.core.domain.App;
import io.github.hoangduoc0603.commercehub.marketplacesim.core.domain.Shop;
import io.github.hoangduoc0603.commercehub.marketplacesim.core.domain.TokenPolicy;
import io.github.hoangduoc0603.commercehub.marketplacesim.dialect.shopee.ShopeeSettings;
import io.github.hoangduoc0603.commercehub.marketplacesim.dialect.shopee.adapter.in.web.ShopeeApi;

// Trang ủy quyền giả lập (SIM-04). Nguồn: https://open.shopee.com/developer-guide/20 (Last Updated 2026-07-24, tra
// 2026-11-29), mục "Generating the authorization link" và "Authorizing from a shop account".
//
// Hai cửa vào:
// - /auth?partner_id&auth_type=seller&redirect_uri&response_type=code[&state]: link hiện hành, không ký.
// - /api/v2/shop/auth_partner?partner_id&timestamp&sign&redirect: link cũ, ký kiểu Public API (vẫn có trong demo
//   code và được nhắc là "legacy links"); timestamp quá 5 phút thì link hết hiệu lực.
// Sim bỏ bước đăng nhập và mã xác minh: "đăng nhập" là chọn Shop theo shop_id. Chỉ hỗ trợ shop account
// (auth_type=seller, trả shop_id), không main account.
@RestController
public class ShopeeAuthPageController {

    // Các mốc hạn ủy quyền có sẵn trên trang của Shopee ("7 days, 30 days, 90 days, 180 days, or 365 days").
    private static final List<Integer> PRESET_DAYS = List.of(7, 30, 90, 180, 365);
    // Nguyên văn tài liệu, mục "Notes on Redirect URL Domain Validation".
    static final String REDIRECT_DOMAIN_MISMATCH =
            "The domain of redirect_uri is not consistent with the Redirect URL Domain declared in console";

    private final CatalogService catalog;
    private final AuthorizationService authorization;
    private final ShopeeSettings settings;

    ShopeeAuthPageController(CatalogService catalog, AuthorizationService authorization, ShopeeSettings settings) {
        this.catalog = catalog;
        this.authorization = authorization;
        this.settings = settings;
    }

    private static final class PageException extends RuntimeException {
        PageException(String message) {
            super(message);
        }
    }

    @GetMapping("/auth")
    ResponseEntity<String> authorize(
            @RequestParam(name = "partner_id", required = false) String partnerId,
            @RequestParam(name = "auth_type", required = false) String authType,
            @RequestParam(name = "redirect_uri", required = false) String redirectUri,
            @RequestParam(name = "response_type", required = false) String responseType,
            @RequestParam(name = "state", required = false) String state) {
        try {
            App app = app(partnerId);
            if (!"seller".equals(authType)) {
                throw new PageException("auth_type must be seller (the simulator only supports shop accounts)");
            }
            if (!"code".equals(responseType)) {
                throw new PageException("response_type must be code");
            }
            checkRedirect(app, redirectUri, settings.redirectIncludesSubdomains());
            return page(HttpStatus.OK, consentForm(app, redirectUri, state));
        } catch (PageException e) {
            return errorPage(e.getMessage());
        }
    }

    // Link cũ: ShopeeApiInterceptor đã kiểm partner_id, timestamp (5 phút) và chữ ký Public API.
    @GetMapping("/api/v2/shop/auth_partner")
    @ShopeeApi(ShopeeApi.Type.PUBLIC)
    ResponseEntity<String> legacyAuthorize(
            @RequestParam(name = "partner_id") String partnerId,
            @RequestParam(name = "redirect", required = false) String redirect) {
        try {
            App app = app(partnerId);
            checkRedirect(app, redirect, settings.redirectIncludesSubdomains());
            return page(HttpStatus.OK, consentForm(app, redirect, null));
        } catch (PageException e) {
            return errorPage(e.getMessage());
        }
    }

    // Nhà bán bấm "Confirm Authorization": cấp code (một lần, 10 phút) rồi chuyển về redirect_uri kèm code, shop_id
    // và state nguyên văn.
    @PostMapping(path = "/auth/confirm", consumes = MediaType.APPLICATION_FORM_URLENCODED_VALUE)
    ResponseEntity<String> confirm(
            @RequestParam(name = "partner_id", required = false) String partnerId,
            @RequestParam(name = "redirect_uri", required = false) String redirectUri,
            @RequestParam(name = "state", required = false) String state,
            @RequestParam(name = "shop_id", required = false) String shopId,
            @RequestParam(name = "authorization_days", required = false) String authorizationDays) {
        try {
            App app = app(partnerId);
            checkRedirect(app, redirectUri, settings.redirectIncludesSubdomains());
            long shop = parsePositive(shopId, "shop_id");
            long days = parsePositive(authorizationDays, "authorization_days");
            TokenPolicy policy = settings.tokenPolicy();
            long maxDays = policy.maxAuthorization().toDays();
            if (days > maxDays) {
                throw new PageException("authorization period must be within " + maxDays + " days");
            }
            String code;
            try {
                code = authorization.issueCode(policy, app.partnerId(), shop, Duration.ofDays(days));
            } catch (AuthorizationException e) {
                throw new PageException(switch (e.reason()) {
                    case SHOP_UNKNOWN -> "shop " + shop + " does not exist";
                    case PERIOD_OUT_OF_RANGE -> "authorization period must be within " + maxDays + " days";
                    default -> "authorization failed";
                });
            }
            // state là chuỗi tùy ý của nhà phát triển: mã hóa thành một tham số query, rồi build(true) để phần đã có
            // của redirect_uri giữ nguyên, không bị mã hóa lần hai.
            UriComponentsBuilder location = UriComponentsBuilder.fromUriString(redirectUri)
                    .queryParam("code", code)
                    .queryParam("shop_id", shop);
            if (state != null) {
                location.queryParam("state", UriUtils.encodeQueryParam(state, StandardCharsets.UTF_8));
            }
            return ResponseEntity.status(HttpStatus.FOUND)
                    .location(location.build(true).toUri())
                    .cacheControl(CacheControl.noStore())
                    .build();
        } catch (PageException e) {
            return errorPage(e.getMessage());
        }
    }

    private App app(String partnerId) {
        if (partnerId == null) {
            throw new PageException("partner_id is required");
        }
        long id;
        try {
            id = Long.parseLong(partnerId);
        } catch (NumberFormatException e) {
            throw new PageException("partner_id is invalid");
        }
        return catalog.findApp(id).orElseThrow(() -> new PageException("partner_id is invalid"));
    }

    // Shopee chỉ kiểm domain của redirect_uri so với Redirect URL Domain của App ("If the ... callback URL domain is
    // empty, the redirect_uri domain is not validated; otherwise, it must match"). Đường dẫn tùy ý, nên
    // /w/{workspaceId}/shops/callback của seller-web hợp lệ (đóng điểm chưa xác minh của spec G1).
    private static void checkRedirect(App app, String redirectUri, boolean includeSubdomains) {
        if (redirectUri == null || redirectUri.isBlank()) {
            throw new PageException("redirect_uri is required");
        }
        URI uri;
        try {
            uri = new URI(redirectUri);
        } catch (URISyntaxException e) {
            throw new PageException("redirect_uri is not a valid URL");
        }
        if (!"https".equalsIgnoreCase(uri.getScheme()) && !"http".equalsIgnoreCase(uri.getScheme())) {
            throw new PageException("redirect_uri must be an http or https URL");
        }
        if (!app.acceptsRedirectHost(uri.getHost(), includeSubdomains)) {
            throw new PageException(REDIRECT_DOMAIN_MISMATCH);
        }
    }

    private static long parsePositive(String value, String name) {
        try {
            long parsed = Long.parseLong(Optional.ofNullable(value).orElse("").trim());
            if (parsed <= 0) {
                throw new PageException(name + " must be positive");
            }
            return parsed;
        } catch (NumberFormatException e) {
            throw new PageException(name + " is required");
        }
    }

    private String consentForm(App app, String redirectUri, String state) {
        long maxDays = settings.maxAuthorization().toDays();
        StringBuilder presets = new StringBuilder();
        PRESET_DAYS.stream().filter(d -> d <= maxDays)
                .forEach(d -> presets.append("<option value=\"").append(d).append("\"></option>"));
        StringBuilder shops = new StringBuilder();
        for (Shop shop : catalog.shopSuggestions()) {
            shops.append("<option value=\"").append(shop.shopId()).append("\">")
                    .append(esc(shop.name())).append("</option>");
        }
        String stateField = state == null ? ""
                : "<input type=\"hidden\" name=\"state\" value=\"" + esc(state) + "\">";
        return """
                <h1>Authorize %s</h1>
                <p>App <strong>%s</strong> (partner_id %d) is requesting access to your shop.</p>
                <form method="post" action="/auth/confirm">
                  <input type="hidden" name="partner_id" value="%d">
                  <input type="hidden" name="redirect_uri" value="%s">
                  %s
                  <label>Shop ID <input name="shop_id" list="shops" inputmode="numeric" required></label>
                  <datalist id="shops">%s</datalist>
                  <label>Authorization validity (days, 1 to %d)
                    <input name="authorization_days" type="number" min="1" max="%d" value="%d" list="presets" required>
                  </label>
                  <datalist id="presets">%s</datalist>
                  <button type="submit">Confirm Authorization</button>
                </form>
                """.formatted(esc(app.name()), esc(app.name()), app.partnerId(), app.partnerId(), esc(redirectUri),
                stateField, shops, maxDays, maxDays, maxDays, presets);
    }

    private static ResponseEntity<String> errorPage(String message) {
        return page(HttpStatus.BAD_REQUEST, "<h1>Authorization failed</h1><p class=\"error\">" + esc(message) + "</p>");
    }

    private static ResponseEntity<String> page(HttpStatus status, String body) {
        String html = """
                <!doctype html>
                <html lang="en"><head><meta charset="utf-8"><title>Shopee Open Platform (simulator)</title>
                <meta name="viewport" content="width=device-width, initial-scale=1">
                <style>body{font-family:system-ui,sans-serif;max-width:32rem;margin:2rem auto;padding:0 1rem}
                label{display:block;margin:1rem 0}input{display:block;width:100%%;padding:.4rem}
                button{padding:.6rem 1rem}.error{color:#b00020}</style></head>
                <body><p><em>marketplace-sim: simulated Shopee authorization, not the real Shopee.</em></p>%s</body></html>
                """.formatted(body);
        return ResponseEntity.status(status)
                .contentType(new MediaType(MediaType.TEXT_HTML, StandardCharsets.UTF_8))
                .cacheControl(CacheControl.noStore())
                .body(html);
    }

    private static String esc(String value) {
        return HtmlUtils.htmlEscape(value, StandardCharsets.UTF_8.name());
    }
}
