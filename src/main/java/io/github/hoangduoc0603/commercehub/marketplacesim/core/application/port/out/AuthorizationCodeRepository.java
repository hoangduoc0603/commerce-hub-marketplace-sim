package io.github.hoangduoc0603.commercehub.marketplacesim.core.application.port.out;

import java.time.Instant;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import io.github.hoangduoc0603.commercehub.marketplacesim.core.domain.AuthorizationCode;

public interface AuthorizationCodeRepository extends JpaRepository<AuthorizationCode, String>, InsertRepository<AuthorizationCode> {

    // Dùng code một lần: chỉ một transaction đổi được used_at từ NULL. Transaction thứ hai cùng code chờ khóa dòng,
    // đánh giá lại WHERE sau khi transaction đầu commit (READ COMMITTED) và nhận 0 dòng.
    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("""
            update AuthorizationCode c set c.usedAt = :now
            where c.code = :code and c.usedAt is null and c.expiresAt > :now
            """)
    int claim(@Param("code") String code, @Param("now") Instant now);
}
