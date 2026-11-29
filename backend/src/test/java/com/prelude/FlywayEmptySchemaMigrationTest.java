package com.prelude;

import static org.assertj.core.api.Assertions.assertThat;

import org.flywaydb.core.Flyway;
import org.flywaydb.core.api.output.MigrateResult;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DriverManagerDataSource;

@EnabledIfEnvironmentVariable(named = "PRELUDE_FLYWAY_SMOKE", matches = "true")
class FlywayEmptySchemaMigrationTest {

    @Test
    void migratesAnEmptyDatabaseToTheCurrentBaseline() {
        String url = System.getenv("PRELUDE_FLYWAY_SMOKE_URL");
        String username = System.getenv("PRELUDE_FLYWAY_SMOKE_USERNAME");
        String password = System.getenv("PRELUDE_FLYWAY_SMOKE_PASSWORD");
        Flyway flyway = Flyway.configure()
            .dataSource(url, username, password)
            .locations("classpath:db/migration")
            .validateOnMigrate(true)
            .load();

        MigrateResult result = flyway.migrate();

        assertThat(result.migrationsExecuted).isEqualTo(1);
        assertThat(flyway.info().pending()).isEmpty();
        assertThat(flyway.info().current()).isNotNull();

        DriverManagerDataSource dataSource = new DriverManagerDataSource();
        dataSource.setUrl(url);
        dataSource.setUsername(username);
        dataSource.setPassword(password);
        JdbcTemplate jdbc = new JdbcTemplate(dataSource);
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM interview_contract", Integer.class)).isOne();
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM interview_turn", Integer.class)).isEqualTo(4);
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM interview_assessment", Integer.class)).isEqualTo(4);
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM interview_message", Integer.class)).isEqualTo(13);
        assertThat(jdbc.queryForList("SELECT boundary_seq FROM interview_stage ORDER BY id", Integer.class))
            .containsExactly(0, 3, 6, 9);
        assertThat(jdbc.queryForList("SELECT status FROM interview_turn ORDER BY id", String.class))
            .containsOnly("COMPLETED");
        assertThat(jdbc.queryForList("SELECT score FROM interview_assessment ORDER BY id", Integer.class))
            .containsExactly(7, 7, 6, 6);
        assertThat(jdbc.queryForObject(
            "SELECT JSON_UNQUOTE(JSON_EXTRACT(context_snapshot_json, '$.prompts.judge')) FROM interview_contract",
            String.class)).isNotBlank();
    }
}
