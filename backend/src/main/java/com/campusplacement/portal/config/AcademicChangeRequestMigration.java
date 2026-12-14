package com.campusplacement.portal.config;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.SQLException;
import java.util.Locale;

import javax.sql.DataSource;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.ConnectionCallback;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionTemplate;

/** Idempotent PostgreSQL migration for academic profile change requests. */
@Component
public class AcademicChangeRequestMigration implements ApplicationRunner {
    private static final Logger log = LoggerFactory.getLogger(AcademicChangeRequestMigration.class);
    // Reserved lock namespace/key for this schema migration; transaction-scoped so
    // PostgreSQL releases it automatically on commit, rollback, or connection loss.
    private static final int ADVISORY_LOCK_NAMESPACE = 0x435050;
    private static final int ADVISORY_LOCK_KEY = 0x414352;
    private final DataSource dataSource;
    private final JdbcTemplate jdbc;
    private final TransactionTemplate tx;

    public AcademicChangeRequestMigration(DataSource dataSource, JdbcTemplate jdbc, TransactionTemplate tx) {
        this.dataSource = dataSource;
        this.jdbc = jdbc;
        this.tx = tx;
    }

    @Override
    public void run(ApplicationArguments args) {
        if (!isPostgres()) {
            log.info("Skipping PostgreSQL academic change request migration on non-PostgreSQL database");
            return;
        }
        try {
            tx.executeWithoutResult(status -> migrate());
        } catch (RuntimeException e) {
            log.error("Academic change request schema migration failed; application startup will stop", e);
            throw new IllegalStateException("Academic change request schema migration failed", e);
        }
    }

    /** Runs all DDL in one transaction, serialized across application instances. */
    void migrate() {
        acquireAdvisoryTransactionLock();

        jdbc.execute("CREATE TABLE IF NOT EXISTS academic_profile_change_requests ("
                + "id BIGSERIAL PRIMARY KEY, student_id BIGINT NOT NULL REFERENCES students(id), "
                + "current_branch VARCHAR(255), requested_branch VARCHAR(255), "
                + "current_cgpa DOUBLE PRECISION, requested_cgpa DOUBLE PRECISION, "
                + "current_roll_number VARCHAR(40), requested_roll_number VARCHAR(40), "
                + "current_backlogs INTEGER, requested_backlogs INTEGER, "
                + "current_graduation_year INTEGER, requested_graduation_year INTEGER, "
                + "status VARCHAR(16) NOT NULL, "
                + "requested_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP, "
                + "reviewed_at TIMESTAMP WITH TIME ZONE, reviewed_by BIGINT REFERENCES users(id), "
                + "rejection_reason VARCHAR(1000))");
        jdbc.execute("ALTER TABLE academic_profile_change_requests ADD COLUMN IF NOT EXISTS current_roll_number VARCHAR(40)");
        jdbc.execute("ALTER TABLE academic_profile_change_requests ADD COLUMN IF NOT EXISTS requested_roll_number VARCHAR(40)");
        jdbc.execute("ALTER TABLE academic_profile_change_requests ADD COLUMN IF NOT EXISTS current_backlogs INTEGER");
        jdbc.execute("ALTER TABLE academic_profile_change_requests ADD COLUMN IF NOT EXISTS requested_backlogs INTEGER");
        jdbc.execute("ALTER TABLE academic_profile_change_requests ADD COLUMN IF NOT EXISTS current_graduation_year INTEGER");
        jdbc.execute("ALTER TABLE academic_profile_change_requests ADD COLUMN IF NOT EXISTS requested_graduation_year INTEGER");
        // The first workflow version required branch and CGPA. Nullable requested
        // values now mean “leave this field unchanged” for partial submissions.
        jdbc.execute("ALTER TABLE academic_profile_change_requests ALTER COLUMN requested_branch DROP NOT NULL");
        jdbc.execute("ALTER TABLE academic_profile_change_requests ALTER COLUMN requested_cgpa DROP NOT NULL");
        jdbc.execute("CREATE INDEX IF NOT EXISTS idx_academic_requests_student_time "
                + "ON academic_profile_change_requests(student_id, requested_at DESC)");
        jdbc.execute("CREATE INDEX IF NOT EXISTS idx_academic_requests_status_time "
                + "ON academic_profile_change_requests(status, requested_at DESC)");
        jdbc.execute("CREATE UNIQUE INDEX IF NOT EXISTS uq_academic_request_one_pending_per_student "
                + "ON academic_profile_change_requests(student_id) WHERE status = 'PENDING'");

        // Hibernate may have created the entity table before this ApplicationRunner
        // executes. Add the same named checks whether the table is new or pre-existing.
        jdbc.execute("DO $$ BEGIN "
                + "IF NOT EXISTS (SELECT 1 FROM pg_constraint WHERE conrelid = to_regclass('academic_profile_change_requests') "
                + "AND conname = 'academic_request_status_check') THEN "
                + "ALTER TABLE academic_profile_change_requests ADD CONSTRAINT academic_request_status_check "
                + "CHECK (status IN ('PENDING','APPROVED','REJECTED')); END IF; "
                + "IF NOT EXISTS (SELECT 1 FROM pg_constraint WHERE conrelid = to_regclass('academic_profile_change_requests') "
                + "AND conname = 'academic_request_cgpa_check') THEN "
                + "ALTER TABLE academic_profile_change_requests ADD CONSTRAINT academic_request_cgpa_check "
                + "CHECK (requested_cgpa IS NULL OR (requested_cgpa >= 0 AND requested_cgpa <= 10)); END IF; "
                + "IF NOT EXISTS (SELECT 1 FROM pg_constraint WHERE conrelid = to_regclass('academic_profile_change_requests') "
                + "AND conname = 'academic_request_roll_number_check') THEN "
                + "ALTER TABLE academic_profile_change_requests ADD CONSTRAINT academic_request_roll_number_check "
                + "CHECK (requested_roll_number IS NULL OR (length(btrim(requested_roll_number)) > 0 "
                + "AND length(requested_roll_number) <= 40)); END IF; "
                + "IF NOT EXISTS (SELECT 1 FROM pg_constraint WHERE conrelid = to_regclass('academic_profile_change_requests') "
                + "AND conname = 'academic_request_backlogs_check') THEN "
                + "ALTER TABLE academic_profile_change_requests ADD CONSTRAINT academic_request_backlogs_check "
                + "CHECK (requested_backlogs IS NULL OR requested_backlogs >= 0); END IF; "
                + "IF NOT EXISTS (SELECT 1 FROM pg_constraint WHERE conrelid = to_regclass('academic_profile_change_requests') "
                + "AND conname = 'academic_request_graduation_year_check') THEN "
                + "ALTER TABLE academic_profile_change_requests ADD CONSTRAINT academic_request_graduation_year_check "
                + "CHECK (requested_graduation_year IS NULL OR requested_graduation_year BETWEEN 1990 AND 2100); END IF; END $$");
    }

    private void acquireAdvisoryTransactionLock() {
        jdbc.execute((ConnectionCallback<Void>) connection -> {
            try (PreparedStatement statement = connection.prepareStatement("SELECT pg_advisory_xact_lock(?, ?)")) {
                statement.setInt(1, ADVISORY_LOCK_NAMESPACE);
                statement.setInt(2, ADVISORY_LOCK_KEY);
                statement.execute();
            }
            return null;
        });
    }

    private boolean isPostgres() {
        try (Connection connection = dataSource.getConnection()) {
            return connection.getMetaData().getDatabaseProductName().toLowerCase(Locale.ROOT).contains("postgresql");
        } catch (SQLException e) {
            log.error("Could not determine database type for academic change request migration; application startup will stop", e);
            throw new IllegalStateException("Could not determine database type for academic change request migration", e);
        }
    }
}
