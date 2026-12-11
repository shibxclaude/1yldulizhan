package com.globalshop.config;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.concurrent.atomic.AtomicInteger;

import org.flywaydb.core.Flyway;
import org.flywaydb.core.api.configuration.FluentConfiguration;
import org.junit.jupiter.api.Test;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;

import com.globalshop.PostgresIntegrationTest;

/**
 * Runs the real migrations on fresh databases (in the shared test container) with demo data on and off.
 * No Spring context: only Flyway plus {@link DemoDataFlyway}.
 */
@Testcontainers(disabledWithoutDocker = true)
class DemoDataFlywayTest {

    private static final AtomicInteger DATABASES = new AtomicInteger();

    @Test
    void productionDatabaseHasNoSampleCatalog() throws SQLException {
        String url = freshDatabase();
        flyway(url, false).migrate();

        assertThat(count(url, "select count(*) from products")).isZero();
        assertThat(count(url, "select count(*) from categories")).isZero();
        assertThat(count(url, "select count(*) from flyway_schema_history where version = '2'")).isZero();
        assertThat(count(url, "select count(*) from flyway_schema_history where version = '7' and success"))
                .isOne();
    }

    @Test
    void demoDataCannotBeAddedToAnExistingShop() throws SQLException {
        String url = freshDatabase();
        flyway(url, false).migrate();

        assertThatThrownBy(() -> flyway(url, true).migrate())
                .hasMessageContaining("2");
        assertThat(count(url, "select count(*) from products")).isZero();
    }

    @Test
    void developmentDatabaseGetsSampleCatalogAndStillStartsWithTheFlagOff() throws SQLException {
        String url = freshDatabase();
        flyway(url, true).migrate();
        assertThat(count(url, "select count(*) from products")).isEqualTo(4);
        assertThat(count(url, "select count(*) from product_variants")).isEqualTo(8);

        // Existing dev databases (V2 applied) keep working without SHOP_DEMO_DATA.
        Flyway off = flyway(url, false);
        off.validate();
        assertThat(off.migrate().migrationsExecuted).isZero();
        assertThat(count(url, "select count(*) from products")).isEqualTo(4);
    }

    @Test
    void refusedOnHttpsShop() {
        DemoDataFlyway customizer = new DemoDataFlyway(true, "https://shop.example.com");
        assertThatThrownBy(() -> customizer.customize(new FluentConfiguration()))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("SHOP_DEMO_DATA");
    }

    private static Flyway flyway(String url, boolean demoData) {
        PostgreSQLContainer pg = PostgresIntegrationTest.postgres();
        FluentConfiguration configuration = Flyway.configure()
                .dataSource(url, pg.getUsername(), pg.getPassword())
                .locations("classpath:db/migration");
        new DemoDataFlyway(demoData, "http://localhost:8080").customize(configuration);
        return configuration.load();
    }

    private static String freshDatabase() throws SQLException {
        PostgreSQLContainer pg = PostgresIntegrationTest.postgres();
        String name = "demo_flyway_" + DATABASES.incrementAndGet() + "_" + ProcessHandle.current().pid();
        try (Connection c = DriverManager.getConnection(pg.getJdbcUrl(), pg.getUsername(), pg.getPassword());
             Statement s = c.createStatement()) {
            s.execute("create database " + name);
        }
        return pg.getJdbcUrl().replaceFirst("/[^/?]+(\\?|$)", "/" + name + "$1");
    }

    private static long count(String url, String sql) throws SQLException {
        PostgreSQLContainer pg = PostgresIntegrationTest.postgres();
        try (Connection c = DriverManager.getConnection(url, pg.getUsername(), pg.getPassword());
             Statement s = c.createStatement(); ResultSet rs = s.executeQuery(sql)) {
            rs.next();
            return rs.getLong(1);
        }
    }
}
