package com.globalshop;

import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;

/**
 * Base for integration tests: the full app against a real PostgreSQL 19 in Docker (skipped without Docker).
 * One container for the whole run; subclasses share the Spring context because the configuration is identical.
 */
@SpringBootTest(properties = {
        "shop.payment.provider=mock",
        "shop.demo-data=true",
        "shop.admin.password=",
        "shop.base-url=http://localhost"
})
@AutoConfigureMockMvc
@Testcontainers(disabledWithoutDocker = true)
public abstract class PostgresIntegrationTest {

    @ServiceConnection
    static final PostgreSQLContainer POSTGRES = new PostgreSQLContainer("postgres:19");

    static {
        POSTGRES.start();
    }

    /** The shared container, for tests that need their own databases in it. */
    public static PostgreSQLContainer postgres() {
        return POSTGRES;
    }
}
