package io.github.hoangduoc0603.commercehub.marketplacesim;

import static org.assertj.core.api.Assertions.assertThat;

import java.sql.ResultSet;

import javax.sql.DataSource;

import com.zaxxer.hikari.HikariDataSource;

import org.junit.jupiter.api.Test;
import org.springframework.boot.builder.SpringApplicationBuilder;
import org.springframework.boot.web.server.context.WebServerApplicationContext;
import org.springframework.context.ConfigurableApplicationContext;
import org.testcontainers.postgresql.PostgreSQLContainer;

// Profile migrate (Job PreSync, ticket 15): chạy Flyway bằng marketplace_sim_migrator rồi thoát, không mở cổng nào
// (cả cổng admin), không mở pool runtime. Như MigrateProfileTests của hello.
class MigrateProfileTests {

    @Test
    void migrateProfileRunsFlywayWithoutWebServer() throws Exception {
        try (var postgres = new PostgreSQLContainer(TestcontainersConfiguration.POSTGRES_IMAGE)
                .withDatabaseName("marketplace_sim")
                .withInitScript("testcontainers/marketplace-sim-roles.sql")) {
            postgres.start();

            try (ConfigurableApplicationContext context = new SpringApplicationBuilder(MarketplaceSimApplication.class)
                    .profiles("migrate")
                    .run("--spring.flyway.url=" + postgres.getJdbcUrl(),
                         "--spring.flyway.user=marketplace_sim_migrator",
                         "--spring.flyway.password=" + TestcontainersConfiguration.MIGRATOR_PASSWORD)) {
                assertThat(context).isNotInstanceOf(WebServerApplicationContext.class);
                assertThat(context.getBean(DataSource.class).unwrap(HikariDataSource.class).isRunning()).isFalse();
            }

            try (var conn = postgres.createConnection("");
                 ResultSet rs = conn.createStatement().executeQuery(
                         "select count(*) from flyway_schema_history where success")) {
                rs.next();
                assertThat(rs.getInt(1)).isPositive();
            }
        }
    }
}
