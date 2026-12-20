package com.makerverse.platform.persistence;

import org.flywaydb.core.Flyway;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

import javax.sql.DataSource;

@Component
@ConditionalOnProperty(name = "makerverse.migrations.run", havingValue = "true")
public class FlywayMigrationRunner implements ApplicationRunner {
    private final DataSource migrationDataSource;

    public FlywayMigrationRunner(DataSource migrationDataSource) {
        this.migrationDataSource = migrationDataSource;
    }

    @Override
    public void run(ApplicationArguments args) {
        Flyway.configure()
                .dataSource(migrationDataSource)
                .locations("classpath:db/migration")
                .load()
                .migrate();
    }
}
