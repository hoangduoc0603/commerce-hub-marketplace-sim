package io.github.hoangduoc0603.commercehub.marketplacesim.core.application;

import static io.github.hoangduoc0603.commercehub.marketplacesim.core.application.AuthorizationException.Reason.*;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.temporal.ChronoUnit;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import io.github.hoangduoc0603.commercehub.marketplacesim.core.application.port.out.AccessTokenRepository;
import io.github.hoangduoc0603.commercehub.marketplacesim.core.application.port.out.AppRepository;
import io.github.hoangduoc0603.commercehub.marketplacesim.core.application.port.out.AuthorizationCodeRepository;
import io.github.hoangduoc0603.commercehub.marketplacesim.core.application.port.out.RefreshTokenRepository;
import io.github.hoangduoc0603.commercehub.marketplacesim.core.application.port.out.ShopAuthorizationRepository;
import io.github.hoangduoc0603.commercehub.marketplacesim.core.application.port.out.ShopRepository;
import io.github.hoangduoc0603.commercehub.marketplacesim.core.domain.AccessToken;
import io.github.hoangduoc0603.commercehub.marketplacesim.core.domain.AuthorizationCode;
import io.github.hoangduoc0603.commercehub.marketplacesim.core.domain.RandomTokens;
import io.github.hoangduoc0603.commercehub.marketplacesim.core.domain.RefreshToken;
import io.github.hoangduoc0603.commercehub.marketplacesim.core.domain.Shop;
import io.github.hoangduoc0603.commercehub.marketplacesim.core.domain.ShopAuthorization;
import io.github.hoangduoc0603.commercehub.marketplacesim.core.domain.TokenPolicy;

// Vòng đời ủy quyền chung cho mọi sàn: cấp code, đổi code lấy token, refresh xoay vòng, kiểm access token, tua hạn.
// Thời hạn lấy từ TokenPolicy của phương ngữ. Mọi điều kiện hết hạn so với Clock (giờ thật; test thay bằng đồng hồ
// tua được), không so với now() của DB.
@Service
public class AuthorizationService {

    public enum ExpiryTarget {
        ACCESS_TOKEN, REFRESH_TOKEN, AUTHORIZATION
    }

    public record IssuedTokens(String accessToken, String refreshToken, Instant accessTokenExpiresAt) {
    }

    public record ShopAccess(Shop shop, ShopAuthorization authorization) {
    }

    private final AppRepository apps;
    private final ShopRepository shops;
    private final ShopAuthorizationRepository authorizations;
    private final AuthorizationCodeRepository codes;
    private final AccessTokenRepository accessTokens;
    private final RefreshTokenRepository refreshTokens;
    private final Clock clock;

    public AuthorizationService(AppRepository apps, ShopRepository shops, ShopAuthorizationRepository authorizations,
            AuthorizationCodeRepository codes, AccessTokenRepository accessTokens,
            RefreshTokenRepository refreshTokens, Clock clock) {
        this.apps = apps;
        this.shops = shops;
        this.authorizations = authorizations;
        this.codes = codes;
        this.accessTokens = accessTokens;
        this.refreshTokens = refreshTokens;
        this.clock = clock;
    }

    // Nhà bán bấm đồng ý trên trang ủy quyền với hạn đã chọn (SIM-04, SIM-05).
    @Transactional
    public String issueCode(TokenPolicy policy, long partnerId, long shopId, Duration authorizationPeriod) {
        if (!apps.existsById(partnerId)) {
            throw new AuthorizationException(PARTNER_UNKNOWN);
        }
        if (!shops.existsById(shopId)) {
            throw new AuthorizationException(SHOP_UNKNOWN);
        }
        if (authorizationPeriod.isNegative() || authorizationPeriod.isZero()
                || authorizationPeriod.compareTo(policy.maxAuthorization()) > 0) {
            throw new AuthorizationException(PERIOD_OUT_OF_RANGE);
        }
        Instant now = now();
        AuthorizationCode code = new AuthorizationCode(RandomTokens.token(), partnerId, shopId, now,
                now.plus(policy.codeTtl()), now.plus(authorizationPeriod));
        codes.insert(code);
        return code.code();
    }

    @Transactional
    public IssuedTokens exchangeCode(TokenPolicy policy, long partnerId, long shopId, String code) {
        Instant now = now();
        AuthorizationCode found = codes.findById(code)
                .filter(c -> c.partnerId() == partnerId)
                .orElseThrow(() -> new AuthorizationException(CODE_INVALID));
        // Sai shop_id thì không tiêu code: nhà phát triển gửi lại với shop_id đúng vẫn được.
        if (found.shopId() != shopId) {
            throw new AuthorizationException(CODE_SHOP_MISMATCH);
        }
        if (codes.claim(code, now) == 0) {
            throw new AuthorizationException(CODE_INVALID);
        }
        authorizations.upsert(partnerId, shopId, now, found.authorizationExpiresAt());
        // Ủy quyền lại thay cả hai token: refresh token cũ hết hiệu lực, access token cũ còn hạn ân hạn như refresh.
        refreshTokens.revokeUnused(partnerId, shopId, now);
        return issueTokens(policy, partnerId, shopId, now);
    }

    @Transactional
    public IssuedTokens refresh(TokenPolicy policy, long partnerId, long shopId, String refreshToken) {
        Instant now = now();
        RefreshToken found = refreshTokens.findById(refreshToken)
                .filter(r -> r.partnerId() == partnerId)
                .orElseThrow(() -> new AuthorizationException(REFRESH_TOKEN_INVALID));
        if (found.shopId() != shopId) {
            throw new AuthorizationException(REFRESH_TOKEN_SHOP_MISMATCH);
        }
        ShopAuthorization authorization = authorizations.findById(new ShopAuthorization.Key(partnerId, shopId))
                .orElseThrow(() -> new AuthorizationException(NOT_LINKED));
        // "The RefreshAccessToken API must be called within the authorization validity period."
        if (authorization.isExpiredAt(now)) {
            throw new AuthorizationException(AUTHORIZATION_EXPIRED);
        }
        if (found.isExpiredAt(now)) {
            throw new AuthorizationException(REFRESH_TOKEN_EXPIRED);
        }
        // Đã dùng (kể cả bởi một request song song vừa commit): từ chối. Đây là bẫy concurrency của BR-10.
        if (refreshTokens.claim(refreshToken, now) == 0) {
            throw new AuthorizationException(REFRESH_TOKEN_INVALID);
        }
        return issueTokens(policy, partnerId, shopId, now);
    }

    @Transactional(readOnly = true)
    public ShopAccess checkAccess(long partnerId, long shopId, String accessToken) {
        Instant now = now();
        ShopAuthorization authorization = authorizations.findById(new ShopAuthorization.Key(partnerId, shopId))
                .orElseThrow(() -> new AuthorizationException(NOT_LINKED));
        boolean valid = accessTokens.findById(accessToken)
                .filter(t -> t.isValidFor(partnerId, shopId, now))
                .isPresent();
        // Ủy quyền hết hạn thì access token cũng hết hiệu lực (AS-12: sàn trả mã nào ở trường hợp này chưa xác minh).
        if (!valid || authorization.isExpiredAt(now)) {
            throw new AuthorizationException(ACCESS_TOKEN_INVALID);
        }
        Shop shop = shops.findById(shopId).orElseThrow(() -> new AuthorizationException(NOT_LINKED));
        return new ShopAccess(shop, authorization);
    }

    // Admin "hết hạn ngay" (story 102): dựng kịch bản token hết hạn mà không chờ 4 giờ hay 30 ngày.
    @Transactional
    public void expireNow(long partnerId, long shopId, ExpiryTarget target) {
        if (!authorizations.existsById(new ShopAuthorization.Key(partnerId, shopId))) {
            throw new AuthorizationException(NOT_LINKED);
        }
        Instant now = now();
        switch (target) {
            case ACCESS_TOKEN -> accessTokens.capExpiry(partnerId, shopId, now);
            case REFRESH_TOKEN -> refreshTokens.expireUnused(partnerId, shopId, now);
            case AUTHORIZATION -> authorizations.expire(partnerId, shopId, now);
        }
    }

    // Cắt về micro giây, độ chính xác của timestamptz. Instant.now() trên Linux có nano giây; PostgreSQL làm tròn khi lưu,
    // nên hạn "t + 4h" nằm trong DB muộn hơn giá trị Java vừa tính, và so trong Java (isExpiredAt) với so trong SQL
    // (claim ... expires_at > :now) cho hai kết quả khác nhau ở đúng biên. CI đỏ 7 test SIM05 vì lý do này (2026-11-29).
    private Instant now() {
        return clock.instant().truncatedTo(ChronoUnit.MICROS);
    }

    private IssuedTokens issueTokens(TokenPolicy policy, long partnerId, long shopId, Instant now) {
        // "After a new access_token is generated, the previous access_token will remain valid for another 5 minutes".
        accessTokens.capExpiry(partnerId, shopId, now.plus(policy.previousAccessTokenGrace()));
        Instant accessExpiresAt = now.plus(policy.accessTokenTtl());
        AccessToken access = new AccessToken(RandomTokens.token(), partnerId, shopId, now, accessExpiresAt);
        RefreshToken refresh = new RefreshToken(RandomTokens.token(), partnerId, shopId, now,
                now.plus(policy.refreshTokenTtl()));
        accessTokens.insert(access);
        refreshTokens.insert(refresh);
        return new IssuedTokens(access.token(), refresh.token(), accessExpiresAt);
    }
}
