package io.github.hoangduoc0603.commercehub.marketplacesim.core.application.port.out;

import java.time.Instant;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import io.github.hoangduoc0603.commercehub.marketplacesim.core.domain.ShopAuthorization;

public interface ShopAuthorizationRepository extends JpaRepository<ShopAuthorization, ShopAuthorization.Key> {

    // Ủy quyền lần đầu hoặc ủy quyền lại: một câu, không đọc trước (spec G1: upsert viết bằng native query).
    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query(value = """
            insert into shop_authorization (partner_id, shop_id, auth_time, expire_time)
            values (:partnerId, :shopId, :authTime, :expireTime)
            on conflict (partner_id, shop_id)
            do update set auth_time = excluded.auth_time, expire_time = excluded.expire_time
            """, nativeQuery = true)
    void upsert(@Param("partnerId") long partnerId, @Param("shopId") long shopId,
            @Param("authTime") Instant authTime, @Param("expireTime") Instant expireTime);

    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("""
            update ShopAuthorization a set a.expireTime = :now
            where a.partnerId = :partnerId and a.shopId = :shopId and a.expireTime > :now
            """)
    int expire(@Param("partnerId") long partnerId, @Param("shopId") long shopId, @Param("now") Instant now);
}
