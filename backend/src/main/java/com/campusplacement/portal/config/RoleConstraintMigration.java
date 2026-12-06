package com.campusplacement.portal.config;

import java.sql.Connection;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

import javax.sql.DataSource;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionTemplate;

import com.campusplacement.portal.entity.Role;

/**
 * Keeps the database check constraint on users.role in step with the {@link Role} enum.
 *
 * Why: Hibernate created "users_role_check CHECK (role IN ('STUDENT','TPO'))" when the
 * table was first built. ddl-auto=update adds new tables/columns but never updates
 * existing check constraints, so inserting a COMPANY account would fail in production.
 *
 * What it does (PostgreSQL only, at startup, inside one transaction):
 *  - finds CHECK constraints on users that mention "role";
 *  - if one already allows every Role value, does nothing (idempotent);
 *  - otherwise drops those constraints and adds users_role_check with all Role values.
 * It never reads or changes any row: passwords and accounts are untouched.
 * On H2 (dev profile/tests) the table is created fresh from the enum, so it is skipped.
 */
@Component
@Order(Ordered.HIGHEST_PRECEDENCE)
public class RoleConstraintMigration implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(RoleConstraintMigration.class);

    private final DataSource dataSource;
    private final JdbcTemplate jdbc;
    private final TransactionTemplate tx;

    public RoleConstraintMigration(DataSource dataSource, JdbcTemplate jdbc, TransactionTemplate tx) {
        this.dataSource = dataSource;
        this.jdbc = jdbc;
        this.tx = tx;
    }

    @Override
    public void run(ApplicationArguments args) {
        if (!isPostgres()) {
            return;
        }
        String expected = expectedDefinitionValues();
        tx.executeWithoutResult(status -> migrate(expected));
    }

    void migrate(String quotedValues) {
        List<Map<String, Object>> checks = jdbc.queryForList(
                "SELECT conname, pg_get_constraintdef(oid) AS def FROM pg_constraint "
                        + "WHERE conrelid = to_regclass('public.users') AND contype = 'c'");
        List<Map<String, Object>> roleChecks = checks.stream()
                .filter(c -> String.valueOf(c.get("def")).toLowerCase().contains("role"))
                .toList();

        boolean upToDate = roleChecks.stream()
                .anyMatch(c -> Arrays.stream(Role.values())
                        .allMatch(r -> String.valueOf(c.get("def")).contains("'" + r.name() + "'")));
        if (upToDate) {
            return;
        }
        for (Map<String, Object> c : roleChecks) {
            String name = String.valueOf(c.get("conname"));
            jdbc.execute("ALTER TABLE users DROP CONSTRAINT \"" + name.replace("\"", "\"\"") + "\"");
        }
        jdbc.execute("ALTER TABLE users ADD CONSTRAINT users_role_check CHECK (role IN (" + quotedValues + "))");
        log.info("Schema migration: users.role constraint now allows {}", quotedValues);
    }

    /** 'STUDENT','TPO','COMPANY' — enum names only (letters/underscore), so safe to inline. */
    static String expectedDefinitionValues() {
        return Arrays.stream(Role.values())
                .map(r -> "'" + r.name() + "'")
                .collect(Collectors.joining(","));
    }

    private boolean isPostgres() {
        try (Connection c = dataSource.getConnection()) {
            return c.getMetaData().getDatabaseProductName().toLowerCase().contains("postgres");
        } catch (Exception e) {
            log.warn("Could not determine database type; skipping users.role constraint check");
            return false;
        }
    }

}
