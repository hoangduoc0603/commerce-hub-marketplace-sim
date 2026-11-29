package io.github.hoangduoc0603.commercehub.marketplacesim.dialect.shopee;

import java.time.Duration;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.function.Consumer;

import org.springframework.boot.convert.DurationStyle;
import org.springframework.stereotype.Component;

import io.github.hoangduoc0603.commercehub.marketplacesim.core.application.SettingContributor;
import io.github.hoangduoc0603.commercehub.marketplacesim.core.application.SettingDefinition;
import io.github.hoangduoc0603.commercehub.marketplacesim.core.application.SettingService;
import io.github.hoangduoc0603.commercehub.marketplacesim.core.domain.TokenPolicy;
import io.github.hoangduoc0603.commercehub.marketplacesim.dialect.shopee.ShopeeProperties.ExpireInFormat;
import io.github.hoangduoc0603.commercehub.marketplacesim.dialect.shopee.ShopeeProperties.RedirectDomainMatch;

// Giá trị hiệu lực của cấu hình Shopee: ghi đè qua admin API (nếu có) thắng application.yaml (SIM-02).
@Component
public class ShopeeSettings implements SettingContributor {

    static final String MAX_AUTHORIZATION = "shopee.max-authorization";
    static final String EXPIRE_IN_FORMAT = "shopee.expire-in-format";
    static final String ERROR_HTTP_STATUS_PREFIX = "shopee.error-http-status.";
    static final String FUTURE_TIMESTAMP_TOLERANCE = "shopee.future-timestamp-tolerance";
    static final String REDIRECT_DOMAIN_MATCH = "shopee.redirect-domain-match";
    static final String TOKEN_GET_SHOP_ID_LIST = "shopee.token-get-shop-id-list";

    // Mã error không có trong bảng sim.shopee.error-http-status.
    private static final int DEFAULT_ERROR_STATUS = 400;
    // Ủy quyền ngắn nhất có ý nghĩa: một ngày (trang ủy quyền chọn theo ngày).
    private static final Duration MIN_MAX_AUTHORIZATION = Duration.ofDays(1);

    private final ShopeeProperties properties;
    private final SettingService settings;

    public ShopeeSettings(ShopeeProperties properties, SettingService settings) {
        this.properties = properties;
        this.settings = settings;
    }

    // Timestamp cũ: "within 5 minutes of a timestamp" (đã xác minh, chỉ chỉnh ở application.yaml).
    public Duration timestampTolerance() {
        return properties.timestampTolerance();
    }

    // AS-13: timestamp ở tương lai được lệch bao nhiêu.
    public Duration futureTimestampTolerance() {
        return settings.override(FUTURE_TIMESTAMP_TOLERANCE).map(DurationStyle::detectAndParse)
                .orElse(properties.futureTimestampTolerance());
    }

    // AS-13.
    public boolean redirectIncludesSubdomains() {
        return settings.override(REDIRECT_DOMAIN_MATCH).map(RedirectDomainMatch::valueOf)
                .orElse(properties.redirectDomainMatch()) == RedirectDomainMatch.INCLUDE_SUBDOMAINS;
    }

    // AS-13.
    public boolean tokenGetShopIdList() {
        return settings.override(TOKEN_GET_SHOP_ID_LIST).map(Boolean::parseBoolean)
                .orElse(properties.tokenGetShopIdList());
    }

    public Duration accessTokenTtl() {
        return properties.accessTokenTtl();
    }

    public Duration maxAuthorization() {
        return settings.override(MAX_AUTHORIZATION).map(DurationStyle::detectAndParse)
                .orElse(properties.maxAuthorization());
    }

    public ExpireInFormat expireInFormat() {
        return settings.override(EXPIRE_IN_FORMAT).map(ExpireInFormat::valueOf).orElse(properties.expireInFormat());
    }

    public int httpStatus(ShopeeError error) {
        return settings.override(ERROR_HTTP_STATUS_PREFIX + error.error()).map(Integer::parseInt)
                .orElseGet(() -> configuredStatus(error.error()));
    }

    public TokenPolicy tokenPolicy() {
        return new TokenPolicy(properties.codeTtl(), properties.accessTokenTtl(), properties.refreshTokenTtl(),
                properties.previousAccessTokenGrace(), maxAuthorization());
    }

    @Override
    public List<SettingDefinition> settingDefinitions() {
        List<SettingDefinition> definitions = new ArrayList<>();
        definitions.add(definition(MAX_AUTHORIZATION,
                "SIM-05: hạn ủy quyền tối đa nhà bán chọn được (Duration, ví dụ 365d)",
                DurationStyle.SIMPLE.print(properties.maxAuthorization(), ChronoUnit.DAYS),
                value -> {
                    Duration parsed = DurationStyle.detectAndParse(value);
                    if (parsed.compareTo(MIN_MAX_AUTHORIZATION) < 0) {
                        throw new IllegalArgumentException("must be at least 1d");
                    }
                }));
        definitions.add(definition(EXPIRE_IN_FORMAT,
                "AS-11: đơn vị expire_in khi cấp token (SECONDS hoặc UNIX_TIMESTAMP)",
                properties.expireInFormat().name(),
                ExpireInFormat::valueOf));
        definitions.add(definition(FUTURE_TIMESTAMP_TOLERANCE,
                "AS-13: lệch tối đa cho timestamp ở tương lai (Duration, ví dụ 5m; 0s là không nhận)",
                DurationStyle.SIMPLE.print(properties.futureTimestampTolerance(), ChronoUnit.SECONDS),
                value -> {
                    if (DurationStyle.detectAndParse(value).isNegative()) {
                        throw new IllegalArgumentException("must not be negative");
                    }
                }));
        definitions.add(definition(REDIRECT_DOMAIN_MATCH,
                "AS-13: Redirect URL Domain khớp đúng host (EXACT) hay cả subdomain (INCLUDE_SUBDOMAINS)",
                properties.redirectDomainMatch().name(),
                RedirectDomainMatch::valueOf));
        definitions.add(definition(TOKEN_GET_SHOP_ID_LIST,
                "AS-13: token/get gọi bằng shop_id có trả shop_id_list không (true hoặc false)",
                Boolean.toString(properties.tokenGetShopIdList()),
                value -> {
                    if (!value.equals("true") && !value.equals("false")) {
                        throw new IllegalArgumentException("must be true or false");
                    }
                }));
        Arrays.stream(ShopeeError.values()).map(ShopeeError::error).distinct().sorted().forEach(error ->
                definitions.add(definition(ERROR_HTTP_STATUS_PREFIX + error,
                        "AS-12: HTTP status của response có error=" + error,
                        Integer.toString(configuredStatus(error)),
                        value -> {
                            int status = Integer.parseInt(value);
                            if (status < 400 || status > 599) {
                                throw new IllegalArgumentException("must be an HTTP error status 400..599");
                            }
                        })));
        return definitions;
    }

    private int configuredStatus(String error) {
        return properties.errorHttpStatus().getOrDefault(error, DEFAULT_ERROR_STATUS);
    }

    private static SettingDefinition definition(String key, String description, String configured,
            Consumer<String> validator) {
        return new SettingDefinition() {
            @Override
            public String key() {
                return key;
            }

            @Override
            public String description() {
                return description;
            }

            @Override
            public String configuredValue() {
                return configured;
            }

            @Override
            public void validate(String value) {
                try {
                    validator.accept(value);
                } catch (IllegalArgumentException e) {
                    throw new IllegalArgumentException("invalid value for " + key + ": " + e.getMessage(), e);
                }
            }
        };
    }
}
