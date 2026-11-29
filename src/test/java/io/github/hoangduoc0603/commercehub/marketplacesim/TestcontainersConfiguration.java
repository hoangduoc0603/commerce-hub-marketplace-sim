package io.github.hoangduoc0603.commercehub.marketplacesim;

import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.test.context.DynamicPropertyRegistrar;
import org.testcontainers.containers.GenericContainer;
import org.testcontainers.containers.Network;
import org.testcontainers.postgresql.PostgreSQLContainer;
import org.testcontainers.utility.MountableFile;

// PostgreSQL và PgBouncer transaction như pg-main trên lab, chép từ hello (lý do từng dòng ở TestcontainersConfiguration
// của hello). Runtime là marketplace_sim_app qua PgBouncer; Flyway là marketplace_sim_migrator nối thẳng.
@TestConfiguration(proxyBeanMethods = false)
public class TestcontainersConfiguration {

    static final String APP_PASSWORD = "marketplace_sim_app_test";
    static final String MIGRATOR_PASSWORD = "marketplace_sim_migrator_test";

    // Cùng bản với lab (gitops/infra/pg-main/cluster.yaml), như hello.
    static final String POSTGRES_IMAGE = "postgres:18.7";
    static final String PGBOUNCER_IMAGE =
            "ghcr.io/cloudnative-pg/pgbouncer:1.25.2-202609221033-trixie@sha256:b15c428057d1ffbc19fb70496911a5f1a47066dcc1315bf794f4e85ade29e2e5";
    static final int PGBOUNCER_PORT = 6432;

    @Bean
    Network network() {
        return Network.newNetwork();
    }

    @Bean
    PostgreSQLContainer postgres(Network network) {
        return new PostgreSQLContainer(POSTGRES_IMAGE)
                .withNetwork(network)
                .withNetworkAliases("postgres")
                .withDatabaseName("marketplace_sim")
                .withInitScript("testcontainers/marketplace-sim-roles.sql");
    }

    @Bean
    GenericContainer<?> pgbouncer(Network network, PostgreSQLContainer postgres) {
        return new GenericContainer<>(PGBOUNCER_IMAGE)
                .withNetwork(network)
                .dependsOn(postgres)
                .withCopyFileToContainer(
                        MountableFile.forClasspathResource("testcontainers/pgbouncer.ini", 0644),
                        "/etc/pgbouncer/pgbouncer.ini")
                .withCopyFileToContainer(
                        MountableFile.forClasspathResource("testcontainers/userlist.txt", 0644),
                        "/etc/pgbouncer/userlist.txt")
                .withExposedPorts(PGBOUNCER_PORT);
    }

    // Không @ServiceConnection: user mặc định "test" là superuser, test sẽ xanh cả chỗ lab báo "permission denied".
    @Bean
    DynamicPropertyRegistrar databaseProperties(PostgreSQLContainer postgres, GenericContainer<?> pgbouncer) {
        return registry -> {
            registry.add("spring.datasource.url", () -> "jdbc:postgresql://%s:%d/marketplace_sim"
                    .formatted(pgbouncer.getHost(), pgbouncer.getMappedPort(PGBOUNCER_PORT)));
            registry.add("spring.datasource.username", () -> "marketplace_sim_app");
            registry.add("spring.datasource.password", () -> APP_PASSWORD);
            registry.add("spring.flyway.url", postgres::getJdbcUrl);
            registry.add("spring.flyway.user", () -> "marketplace_sim_migrator");
            registry.add("spring.flyway.password", () -> MIGRATOR_PASSWORD);
        };
    }
}
