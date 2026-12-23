package com.anazzm.payledger.support;

import org.flywaydb.core.Flyway;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.flyway.autoconfigure.FlywayMigrationStrategy;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;

/** Rebuilds the schema from the migrations before the tests, so every run starts from the same place. */
@TestConfiguration
public class TestDatabaseConfig {

    @Bean
    FlywayMigrationStrategy cleanThenMigrate(@Value("${spring.datasource.url}") String url) {
        if (!url.replaceAll("\\?.*", "").endsWith("_test")) {
            throw new IllegalStateException("Refusing to clean a database whose name does not end in _test");
        }
        return (Flyway flyway) -> {
            flyway.clean();
            flyway.migrate();
        };
    }
}
