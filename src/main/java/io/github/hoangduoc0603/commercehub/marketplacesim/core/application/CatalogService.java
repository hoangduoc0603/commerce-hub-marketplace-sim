package io.github.hoangduoc0603.commercehub.marketplacesim.core.application;

import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.Optional;

import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import io.github.hoangduoc0603.commercehub.marketplacesim.core.application.port.out.AppRepository;
import io.github.hoangduoc0603.commercehub.marketplacesim.core.application.port.out.ShopRepository;
import io.github.hoangduoc0603.commercehub.marketplacesim.core.domain.App;
import io.github.hoangduoc0603.commercehub.marketplacesim.core.domain.RandomTokens;
import io.github.hoangduoc0603.commercehub.marketplacesim.core.domain.Shop;

// App và Shop của sàn, tạo qua admin API (story 102, SIM-03).
@Service
public class CatalogService {

    private final AppRepository apps;
    private final ShopRepository shops;
    private final Clock clock;

    public CatalogService(AppRepository apps, ShopRepository shops, Clock clock) {
        this.apps = apps;
        this.shops = shops;
        this.clock = clock;
    }

    public static class AppAlreadyExistsException extends RuntimeException {
        public AppAlreadyExistsException(long partnerId) {
            super("partner_id " + partnerId + " already exists");
        }
    }

    // partnerId và partnerKey tùy chọn: lab cần giá trị cố định để khớp Sealed Secret của connector.
    @Transactional
    public App createApp(String name, String redirectDomain, Long partnerId, String partnerKey) {
        long id = partnerId != null ? partnerId : nextFreePartnerId();
        if (apps.existsById(id)) {
            throw new AppAlreadyExistsException(id);
        }
        App app = new App(id, partnerKey != null ? partnerKey : RandomTokens.hex(32), name, redirectDomain,
                clock.instant());
        apps.insert(app);
        try {
            // Hai request cùng partnerId chạy song song đều qua existsById; khóa chính chặn request sau. flush trong
            // method để vi phạm thành 409 ở đây, không thành 500 lúc commit.
            apps.flush();
        } catch (DataIntegrityViolationException e) {
            throw new AppAlreadyExistsException(id);
        }
        return app;
    }

    // App tạo bằng partnerId cố định có thể trùng số sequence sẽ cấp sau này: bỏ qua số đã có người dùng.
    private long nextFreePartnerId() {
        long id;
        do {
            id = apps.nextPartnerId();
        } while (apps.existsById(id));
        return id;
    }

    @Transactional
    public Shop createShop(String name, String region) {
        Shop shop = new Shop(shops.nextShopIds(1).getFirst(), name, region, clock.instant());
        shops.insert(shop);
        return shop;
    }

    // Tên mỗi Shop là "<namePrefix> <shopId>".
    @Transactional
    public List<Shop> createShops(int count, String namePrefix, String region) {
        Instant now = clock.instant();
        List<Shop> created = shops.nextShopIds(count).stream()
                .map(id -> new Shop(id, namePrefix + " " + id, region, now))
                .toList();
        // INSERT gom lô theo hibernate.jdbc.batch_size (application.yaml): 5 000 Shop là 50 round-trip, không 5 000.
        created.forEach(shops::insert);
        return created;
    }

    @Transactional(readOnly = true)
    public Optional<App> findApp(long partnerId) {
        return apps.findById(partnerId);
    }

    @Transactional(readOnly = true)
    public List<Shop> shopSuggestions() {
        return shops.findTop20ByOrderByShopIdAsc();
    }
}
