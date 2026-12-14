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
            // Emulate the first shipped schema, including a request row that must survive.
            jdbc.execute("CREATE TABLE academic_profile_change_requests ("
                    + "id BIGSERIAL PRIMARY KEY, student_id BIGINT NOT NULL REFERENCES students(id), "
                    + "current_branch VARCHAR(255), requested_branch VARCHAR(255) NOT NULL, "
                    + "current_cgpa DOUBLE PRECISION, requested_cgpa DOUBLE PRECISION NOT NULL, "
                    + "status VARCHAR(16) NOT NULL, requested_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP, "
                    + "reviewed_at TIMESTAMP WITH TIME ZONE, reviewed_by BIGINT REFERENCES users(id), rejection_reason VARCHAR(1000), "
                    + "CONSTRAINT academic_request_status_check CHECK (status IN ('PENDING','APPROVED','REJECTED')), "
                    + "CONSTRAINT academic_request_cgpa_check CHECK (requested_cgpa >= 0 AND requested_cgpa <= 10))");
            Long legacyId = jdbc.queryForObject("INSERT INTO academic_profile_change_requests "
                    + "(student_id,current_branch,requested_branch,current_cgpa,requested_cgpa,status) "
                    + "VALUES (1,'CSE','ECE',7.5,8.2,'APPROVED') RETURNING id", Long.class);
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
            assertEquals(1L, jdbc.queryForObject("SELECT count(*) FROM academic_profile_change_requests "
                    + "WHERE id = ? AND requested_branch = 'ECE' AND requested_cgpa = 8.2", Long.class, legacyId));

            assertThrows(DataIntegrityViolationException.class, () -> jdbc.update(
                    "INSERT INTO academic_profile_change_requests(student_id, requested_branch, requested_cgpa, status) "
                            + "VALUES (1, 'CSE', 8.0, 'INVALID')"));
            assertThrows(DataIntegrityViolationException.class, () -> jdbc.update(
                    "INSERT INTO academic_profile_change_requests(student_id, requested_branch, requested_cgpa, status) "
                            + "VALUES (1, 'CSE', 10.1, 'APPROVED')"));
            assertThrows(DataIntegrityViolationException.class, () -> jdbc.update(
                    "INSERT INTO academic_profile_change_requests(student_id, requested_roll_number, status) "
                            + "VALUES (1, '   ', 'APPROVED')"));
            assertThrows(DataIntegrityViolationException.class, () -> jdbc.update(
                    "INSERT INTO academic_profile_change_requests(student_id, requested_backlogs, status) "
                            + "VALUES (1, -1, 'APPROVED')"));
            assertThrows(DataIntegrityViolationException.class, () -> jdbc.update(
                    "INSERT INTO academic_profile_change_requests(student_id, requested_graduation_year, status) "
                            + "VALUES (1, 2101, 'APPROVED')"));

            // A roll-number-only request is valid; omitted academic fields stay null.
            jdbc.update("INSERT INTO academic_profile_change_requests(student_id, requested_roll_number, status) "
                    + "VALUES (1, 'R-100', 'PENDING')");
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
