package io.github.hoangduoc0603.commercehub.marketplacesim.core.application.port.out;

// INSERT cho entity có ID gán sẵn (token, code, partner_id, shop_id lấy từ sequence). save() của Spring Data không phân
// biệt được entity mới với entity cũ khi ID đã có, nên gọi merge(): SELECT theo ID rồi mới INSERT. insert() gọi thẳng
// persist(): một câu INSERT, gom lô theo hibernate.jdbc.batch_size. Hiện thực: adapter.out.persistence.InsertingJpaRepository.
public interface InsertRepository<T> {

    void insert(T entity);
}
