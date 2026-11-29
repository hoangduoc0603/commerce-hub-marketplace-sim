package io.github.hoangduoc0603.commercehub.marketplacesim.core.adapter.out.persistence;

import jakarta.persistence.EntityManager;

import org.springframework.data.jpa.repository.support.JpaEntityInformation;
import org.springframework.data.jpa.repository.support.SimpleJpaRepository;
import org.springframework.transaction.annotation.Transactional;

import io.github.hoangduoc0603.commercehub.marketplacesim.core.application.port.out.InsertRepository;

// Base class của mọi repository (PersistenceConfiguration): SimpleJpaRepository cộng insert() gọi thẳng persist().
// Spring Data gọi tới đây cho method insert của interface nào extends InsertRepository.
// https://docs.spring.io/spring-data/jpa/reference/repositories/custom-implementations.html
// ("Customize the Base Repository"). Không dùng fragment InsertRepositoryImpl: Spring Data chỉ tìm hiện thực fragment
// dưới package của repository (port.out), mà hiện thực cần EntityManager phải nằm ở tầng adapter.
public class InsertingJpaRepository<T, ID> extends SimpleJpaRepository<T, ID> implements InsertRepository<T> {

    private final EntityManager entityManager;

    public InsertingJpaRepository(JpaEntityInformation<T, ?> entityInformation, EntityManager entityManager) {
        super(entityInformation, entityManager);
        this.entityManager = entityManager;
    }

    // SimpleJpaRepository đặt readOnly cho cả lớp; ghi thì phải mở lại như save().
    @Override
    @Transactional
    public void insert(T entity) {
        entityManager.persist(entity);
    }
}
