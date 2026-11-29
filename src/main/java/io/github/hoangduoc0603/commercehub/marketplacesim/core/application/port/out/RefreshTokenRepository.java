package io.github.hoangduoc0603.commercehub.marketplacesim.core.application.port.out;

import java.time.Instant;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import io.github.hoangduoc0603.commercehub.marketplacesim.core.domain.RefreshToken;

public interface RefreshTokenRepository extends JpaRepository<RefreshToken, String>, InsertRepository<RefreshToken> {

    // Xoay vòng: như AuthorizationCodeRepository.claim, hai refresh song song cùng token chỉ một cái thắng (SIM-05).
    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("""
            update RefreshToken r set r.usedAt = :now
            where r.token = :token and r.usedAt is null and r.expiresAt > :now
            """)
    int claim(@Param("token") String token, @Param("now") Instant now);

    // Ủy quyền lại: refresh token cũ chưa dùng mất hiệu lực ("Re-authorization will refresh both the refresh_token
    // and access_token").
    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("""
            update RefreshToken r set r.usedAt = :now
            where r.partnerId = :partnerId and r.shopId = :shopId and r.usedAt is null
            """)
    int revokeUnused(@Param("partnerId") long partnerId, @Param("shopId") long shopId, @Param("now") Instant now);

    // Admin "hết hạn ngay": refresh token chưa dùng hết hạn (lần refresh sau nhận refresh_token_expired).
    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("""
            update RefreshToken r set r.expiresAt = :now
            where r.partnerId = :partnerId and r.shopId = :shopId and r.usedAt is null and r.expiresAt > :now
            """)
    int expireUnused(@Param("partnerId") long partnerId, @Param("shopId") long shopId, @Param("now") Instant now);
}
