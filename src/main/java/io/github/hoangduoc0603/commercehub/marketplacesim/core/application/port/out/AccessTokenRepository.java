package io.github.hoangduoc0603.commercehub.marketplacesim.core.application.port.out;

import java.time.Instant;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import io.github.hoangduoc0603.commercehub.marketplacesim.core.domain.AccessToken;

public interface AccessTokenRepository extends JpaRepository<AccessToken, String>, InsertRepository<AccessToken> {

    // Hạ hạn mọi access token còn hiệu lực của cặp App × Shop xuống tối đa :cap. Refresh dùng cap = now + 5 phút
    // (token cũ còn dùng được 5 phút); admin "hết hạn ngay" dùng cap = now. Token đã hết hạn sớm hơn thì giữ nguyên.
    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("""
            update AccessToken t set t.expiresAt = :cap
            where t.partnerId = :partnerId and t.shopId = :shopId and t.expiresAt > :cap
            """)
    int capExpiry(@Param("partnerId") long partnerId, @Param("shopId") long shopId, @Param("cap") Instant cap);
}
