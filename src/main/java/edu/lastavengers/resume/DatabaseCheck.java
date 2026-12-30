package edu.lastavengers.resume;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.context.annotation.Profile;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

@Component
@Profile("postgres")
class DatabaseCheck implements ApplicationRunner {
    private static final Logger log = LoggerFactory.getLogger(DatabaseCheck.class);
    private final JdbcTemplate jdbc;

    DatabaseCheck(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public void run(ApplicationArguments args) {
        String database = jdbc.queryForObject("SELECT current_database()", String.class);
        log.info("Connected to PostgreSQL database {}", database);
    }
}
