package com.makerverse.platform.security;

import jakarta.annotation.PostConstruct;
import org.springframework.context.annotation.Profile;
import org.springframework.boot.autoconfigure.condition.ConditionalOnWebApplication;
import org.springframework.core.env.Environment;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

/** Checks the actual connected role before production startup. Does not change database grants. */
@Component
@Profile("production")
@ConditionalOnWebApplication(type = ConditionalOnWebApplication.Type.SERVLET)
public final class RuntimeDatabasePrivilegeValidator {
    private final JdbcTemplate jdbc;
    private final boolean acceptance;

    public RuntimeDatabasePrivilegeValidator(JdbcTemplate jdbc, Environment environment) {
        this.jdbc = jdbc;
        this.acceptance = environment.matchesProfiles("acceptance");
    }

    static final String RESTRICTED_ROLE = """
            SELECT current_user::text = ?
              AND (NOT ? OR (
                pg_has_role(current_user, 'makerverse_app', 'USAGE')
                AND EXISTS (SELECT 1 FROM pg_roles WHERE rolname = 'makerverse_app' AND NOT rolcanlogin)
                AND NOT has_database_privilege(current_user, current_database(), 'TEMP')))
              AND NOT EXISTS (
                SELECT 1 FROM pg_roles r WHERE pg_has_role(current_user, r.oid, 'MEMBER')
                  AND (r.rolsuper OR r.rolcreatedb OR r.rolcreaterole OR r.rolreplication OR r.rolbypassrls))
              AND NOT has_database_privilege(current_user, current_database(), 'CREATE')
              AND NOT has_schema_privilege(current_user, 'public', 'CREATE')
              AND NOT EXISTS (
                SELECT 1 FROM pg_class c JOIN pg_namespace n ON n.oid = c.relnamespace
                WHERE n.nspname = 'public' AND c.relkind IN ('r','p','S','v','m','f')
                  AND pg_has_role(current_user, c.relowner, 'MEMBER'))
            """;

    @PostConstruct public void verify() {
        String expectedRole = acceptance ? "makerverse_acceptance_app" : "makerverse_app";
        if (!Boolean.TRUE.equals(jdbc.queryForObject(RESTRICTED_ROLE, Boolean.class, expectedRole, acceptance)))
            throw new IllegalStateException("Database runtime role is not sufficiently restricted.");
    }
}
