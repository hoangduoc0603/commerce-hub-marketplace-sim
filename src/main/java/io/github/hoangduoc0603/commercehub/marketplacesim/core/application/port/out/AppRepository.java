package io.github.hoangduoc0603.commercehub.marketplacesim.core.application.port.out;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import io.github.hoangduoc0603.commercehub.marketplacesim.core.domain.App;

// Lệch hello (port là interface riêng, adapter JdbcClient trong adapter.out.persistence): với JPA, port là chính interface
// Spring Data, Spring sinh hiện thực lúc chạy, nên không có lớp adapter nào để viết. Chỉ phần Spring Data không sinh
// được (InsertRepository) mới có hiện thực trong adapter.out.persistence (InsertingJpaRepository). Áp cho mọi repository trong package này.
public interface AppRepository extends JpaRepository<App, Long>, InsertRepository<App> {

    @Query(value = "select nextval('app_partner_id_seq')", nativeQuery = true)
    long nextPartnerId();
}
