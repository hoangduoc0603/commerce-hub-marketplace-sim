package io.github.hoangduoc0603.commercehub.marketplacesim.core.adapter.in.admin;

import java.util.List;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import io.github.hoangduoc0603.commercehub.marketplacesim.core.application.AuthorizationException;
import io.github.hoangduoc0603.commercehub.marketplacesim.core.application.AuthorizationService;
import io.github.hoangduoc0603.commercehub.marketplacesim.core.application.AuthorizationService.ExpiryTarget;
import io.github.hoangduoc0603.commercehub.marketplacesim.core.application.CatalogService;
import io.github.hoangduoc0603.commercehub.marketplacesim.core.application.CatalogService.AppAlreadyExistsException;
import io.github.hoangduoc0603.commercehub.marketplacesim.core.domain.App;
import io.github.hoangduoc0603.commercehub.marketplacesim.core.domain.Shop;

// Admin API dựng kịch bản (story 102): tạo App, Shop, "hết hạn ngay" token. Chỉ trên cổng admin (AdminPortConfiguration).
// JSON camelCase như API của commerce-hub; chỉ API Shopee mới dùng snake_case.
@RestController
@AdminApi
@RequestMapping("/admin")
class AdminController {

    // Hostname theo RFC 1123 (nhãn chữ, số, gạch nối, cách nhau bằng dấu chấm). Không scheme, không cổng, không path.
    private static final String HOSTNAME =
            "^(?=.{1,253}$)([A-Za-z0-9]([A-Za-z0-9-]{0,61}[A-Za-z0-9])?)(\\.[A-Za-z0-9]([A-Za-z0-9-]{0,61}[A-Za-z0-9])?)*$";

    private final CatalogService catalog;
    private final AuthorizationService authorization;

    AdminController(CatalogService catalog, AuthorizationService authorization) {
        this.catalog = catalog;
        this.authorization = authorization;
    }

    record CreateAppRequest(
            @NotBlank @Size(max = 100) String name,
            @Pattern(regexp = HOSTNAME) String redirectDomain,
            @Min(0) @Max(4294967295L) Long partnerId,
            @Size(min = 16, max = 128) @Pattern(regexp = "^[\\x21-\\x7e]+$") String partnerKey) {
    }

    record AppResponse(long partnerId, String partnerKey, String name, String redirectDomain) {
        static AppResponse of(App app) {
            return new AppResponse(app.partnerId(), app.partnerKey(), app.name(), app.redirectDomain());
        }
    }

    @PostMapping("/apps")
    @ResponseStatus(HttpStatus.CREATED)
    AppResponse createApp(@Valid @RequestBody CreateAppRequest request) {
        return AppResponse.of(catalog.createApp(request.name(), request.redirectDomain(), request.partnerId(),
                request.partnerKey()));
    }

    record CreateShopRequest(
            @NotBlank @Size(max = 100) String name,
            @Pattern(regexp = "^[A-Z]{2}$") String region) {
    }

    record ShopResponse(long shopId, String name, String region) {
        static ShopResponse of(Shop shop) {
            return new ShopResponse(shop.shopId(), shop.name(), shop.region());
        }
    }

    @PostMapping("/shops")
    @ResponseStatus(HttpStatus.CREATED)
    ShopResponse createShop(@Valid @RequestBody CreateShopRequest request) {
        return ShopResponse.of(catalog.createShop(request.name(), regionOrDefault(request.region())));
    }

    // SIM-03: seed hàng nghìn Shop trong một request. Trần 10 000 mỗi lần để một request không giữ transaction quá lâu.
    record CreateShopBatchRequest(
            @NotNull @Min(1) @Max(10_000) Integer count,
            @Size(min = 1, max = 80) String namePrefix,
            @Pattern(regexp = "^[A-Z]{2}$") String region) {
    }

    record ShopBatchResponse(List<Long> shopIds) {
    }

    @PostMapping("/shops/batch")
    @ResponseStatus(HttpStatus.CREATED)
    ShopBatchResponse createShops(@Valid @RequestBody CreateShopBatchRequest request) {
        String prefix = request.namePrefix() != null ? request.namePrefix() : "Shop";
        List<Shop> shops = catalog.createShops(request.count(), prefix, regionOrDefault(request.region()));
        return new ShopBatchResponse(shops.stream().map(Shop::shopId).toList());
    }

    record ExpireRequest(@NotNull ExpiryTarget target) {
    }

    @PostMapping("/apps/{partnerId}/shops/{shopId}/expire")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void expire(@PathVariable long partnerId, @PathVariable long shopId, @Valid @RequestBody ExpireRequest request) {
        authorization.expireNow(partnerId, shopId, request.target());
    }

    @ExceptionHandler(AppAlreadyExistsException.class)
    ProblemDetail appExists(AppAlreadyExistsException e) {
        return ProblemDetail.forStatusAndDetail(HttpStatus.CONFLICT, e.getMessage());
    }

    @ExceptionHandler(AuthorizationException.class)
    ProblemDetail notLinked(AuthorizationException e) {
        return ProblemDetail.forStatusAndDetail(HttpStatus.NOT_FOUND, "app and shop are not linked");
    }

    // G1 chỉ có Shopee Việt Nam.
    private static String regionOrDefault(String region) {
        return region != null ? region : "VN";
    }
}
