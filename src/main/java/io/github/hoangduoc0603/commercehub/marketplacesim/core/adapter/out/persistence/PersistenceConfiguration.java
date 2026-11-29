package io.github.hoangduoc0603.commercehub.marketplacesim.core.adapter.out.persistence;

import org.springframework.context.annotation.Configuration;
import org.springframework.data.jpa.repository.config.EnableJpaRepositories;

import io.github.hoangduoc0603.commercehub.marketplacesim.MarketplaceSimApplication;

// Khai repository tường minh chỉ để đặt repositoryBaseClass; quét cùng gốc với auto-config của Boot (package của app).
@Configuration(proxyBeanMethods = false)
@EnableJpaRepositories(basePackageClasses = MarketplaceSimApplication.class,
        repositoryBaseClass = InsertingJpaRepository.class)
class PersistenceConfiguration {
}
