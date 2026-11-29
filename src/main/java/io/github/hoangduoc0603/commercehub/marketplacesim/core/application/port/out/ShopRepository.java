package io.github.hoangduoc0603.commercehub.marketplacesim.core.application.port.out;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import io.github.hoangduoc0603.commercehub.marketplacesim.core.domain.Shop;

public interface ShopRepository extends JpaRepository<Shop, Long>, InsertRepository<Shop> {

    // Lấy trước cả lô ID trong một câu, để tạo hàng nghìn Shop không tốn một vòng gọi DB cho mỗi ID.
    @Query(value = "select nextval('shop_shop_id_seq') from generate_series(1, :count)", nativeQuery = true)
    List<Long> nextShopIds(@Param("count") int count);

    // Gợi ý trên trang ủy quyền: vài Shop đầu để người dùng chọn bằng tay khi smoke trên lab.
    List<Shop> findTop20ByOrderByShopIdAsc();
}
