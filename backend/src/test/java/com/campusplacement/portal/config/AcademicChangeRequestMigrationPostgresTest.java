package com.campusplacement.portal.config;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.net.URI;
import java.time.Duration;
import java.util.UUID;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.boot.DefaultApplicationArguments;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DataSourceTransactionManager;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * Opt-in PostgreSQL 16 test. It requires a disposable local database named
 * academic_migration_test and never runs against a remote or production URL.
 */
@EnabledIfEnvironmentVariable(named = "ACADEMIC_MIGRATION_TEST_URL", matches = ".+")
class AcademicChangeRequestMigrationPostgresTest {
    private static final String URL_ENV = "ACADEMIC_MIGRATION_TEST_URL";
    private static final String USER_ENV = "ACADEMIC_MIGRATION_TEST_USERNAME";
    private static final String PASSWORD_ENV = "ACADEMIC_MIGRATION_TEST_PASSWORD";

    @Test
    void postgres16MigrationIsIdempotentSerializedAndEnforcesChecks() throws Exception {
        String baseUrl = System.getenv(URL_ENV);
        assertSafeLocalPostgres16Url(baseUrl);

        DriverManagerDataSource admin = dataSource(baseUrl);
        String schema = "academic_migration_test_" + UUID.randomUUID().toString().replace("-", "");
        JdbcTemplate adminJdbc = new JdbcTemplate(admin);
        adminJdbc.execute("CREATE SCHEMA " + schema);
        String scopedUrl = baseUrl + (baseUrl.contains("?") ? "&" : "?") + "currentSchema=" + schema;

        try {
            DriverManagerDataSource scoped = dataSource(scopedUrl);
            JdbcTemplate jdbc = new JdbcTemplate(scoped);
            jdbc.execute("CREATE TABLE students (id BIGINT PRIMARY KEY)");
            jdbc.execute("CREATE TABLE users (id BIGINT PRIMARY KEY)");
            jdbc.update("INSERT INTO students(id) VALUES (1)");
            TransactionTemplate tx = new TransactionTemplate(new DataSourceTransactionManager(scoped));

            // Two separate migration instances model separate application processes.
            var pool = Executors.newFixedThreadPool(2);
            try {
                var first = pool.submit(() -> new AcademicChangeRequestMigration(scoped, jdbc, tx)
                        .run(new DefaultApplicationArguments(new String[0])));
                var second = pool.submit(() -> new AcademicChangeRequestMigration(scoped, jdbc, tx)
                        .run(new DefaultApplicationArguments(new String[0])));
                first.get(Duration.ofSeconds(30).toMillis(), TimeUnit.MILLISECONDS);
                second.get(Duration.ofSeconds(30).toMillis(), TimeUnit.MILLISECONDS);
            } finally {
                pool.shutdownNow();
            }

            AcademicChangeRequestMigration migration = new AcademicChangeRequestMigration(scoped, jdbc, tx);
            migration.run(new DefaultApplicationArguments(new String[0]));

            assertEquals(16, jdbc.queryForObject("SELECT current_setting('server_version_num')::int / 10000", Integer.class));
            Long statusChecks = jdbc.queryForObject("SELECT count(*) FROM pg_constraint "
                    + "WHERE conrelid = to_regclass('academic_profile_change_requests') "
                    + "AND conname = 'academic_request_status_check'", Long.class);
            Long cgpaChecks = jdbc.queryForObject("SELECT count(*) FROM pg_constraint "
                    + "WHERE conrelid = to_regclass('academic_profile_change_requests') "
                    + "AND conname = 'academic_request_cgpa_check'", Long.class);
            assertEquals(1L, statusChecks);
            assertEquals(1L, cgpaChecks);

            assertThrows(DataIntegrityViolationException.class, () -> jdbc.update(
                    "INSERT INTO academic_profile_change_requests(student_id, requested_branch, requested_cgpa, status) "
                            + "VALUES (1, 'CSE', 8.0, 'INVALID')"));
            assertThrows(DataIntegrityViolationException.class, () -> jdbc.update(
                    "INSERT INTO academic_profile_change_requests(student_id, requested_branch, requested_cgpa, status) "
                            + "VALUES (1, 'CSE', 10.1, 'APPROVED')"));

            jdbc.update("INSERT INTO academic_profile_change_requests(student_id, requested_branch, requested_cgpa, status) "
                    + "VALUES (1, 'CSE', 8.0, 'PENDING')");
            assertThrows(DataIntegrityViolationException.class, () -> jdbc.update(
                    "INSERT INTO academic_profile_change_requests(student_id, requested_branch, requested_cgpa, status) "
                            + "VALUES (1, 'ECE', 8.5, 'PENDING')"));
        } finally {
            adminJdbc.execute("DROP SCHEMA " + schema + " CASCADE");
        }
    }

    @Test
    void migrationFailurePropagatesAndRollsBackPartialSchema() throws Exception {
        String baseUrl = System.getenv(URL_ENV);
        assertSafeLocalPostgres16Url(baseUrl);

        DriverManagerDataSource admin = dataSource(baseUrl);
        JdbcTemplate adminJdbc = new JdbcTemplate(admin);
        String schema = "academic_migration_failure_" + UUID.randomUUID().toString().replace("-", "");
        adminJdbc.execute("CREATE SCHEMA " + schema);
        String scopedUrl = baseUrl + (baseUrl.contains("?") ? "&" : "?") + "currentSchema=" + schema;

        try {
            DriverManagerDataSource scoped = dataSource(scopedUrl);
            JdbcTemplate jdbc = new JdbcTemplate(scoped);
            TransactionTemplate tx = new TransactionTemplate(new DataSourceTransactionManager(scoped));
            AcademicChangeRequestMigration migration = new AcademicChangeRequestMigration(scoped, jdbc, tx);

            assertThrows(IllegalStateException.class,
                    () -> migration.run(new DefaultApplicationArguments(new String[0])));
            assertNull(jdbc.queryForObject("SELECT to_regclass('academic_profile_change_requests')", String.class));
        } finally {
            adminJdbc.execute("DROP SCHEMA " + schema + " CASCADE");
        }
    }

    private static DriverManagerDataSource dataSource(String url) {
        DriverManagerDataSource source = new DriverManagerDataSource();
        source.setDriverClassName("org.postgresql.Driver");
        source.setUrl(url);
        source.setUsername(System.getenv(USER_ENV));
        source.setPassword(System.getenv(PASSWORD_ENV));
        return source;
    }

    private static void assertSafeLocalPostgres16Url(String rawUrl) throws Exception {
        assertNotNull(rawUrl);
        URI uri = URI.create(rawUrl.substring("jdbc:".length()));
        String host = uri.getHost();
        String database = uri.getPath() == null ? "" : uri.getPath().replaceFirst("^/", "");
        if (!("localhost".equalsIgnoreCase(host) || "127.0.0.1".equals(host))
                || !"academic_migration_test".equals(database)) {
            throw new IllegalArgumentException("Refusing migration test URL; use local database academic_migration_test only");
        }
    }
}
