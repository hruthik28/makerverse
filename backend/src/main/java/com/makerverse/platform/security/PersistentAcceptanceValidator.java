package com.makerverse.platform.security;

import org.springframework.context.annotation.Profile;
import org.springframework.core.env.Environment;
import org.springframework.stereotype.Component;

import javax.sql.DataSource;
import java.net.URI;
import java.sql.SQLException;
import java.util.Arrays;

/** Checks the explicitly configured acceptance endpoint before the application starts serving. */
@Component
@Profile("persistent-acceptance")
public final class PersistentAcceptanceValidator {
    // Check effective privileges as well as role attributes. Ownership and direct ACLs
    // can otherwise bypass the restrictions inherited from makerverse_app.
    static final String RESTRICTED_OBJECTS = """
            WITH allowed(name, privileges) AS (VALUES
              ('app_user', 'SELECT,INSERT,UPDATE,DELETE'),
              ('project', 'SELECT,INSERT,UPDATE'),
              ('project_revision', 'SELECT,INSERT'),
              ('paper_configuration', 'SELECT,INSERT'),
              ('brick_catalogue_release', 'SELECT'),
              ('brick_configuration', 'SELECT,INSERT'),
              ('book_configuration', 'SELECT,INSERT'),
              ('template_application_receipt', 'SELECT,INSERT'),
              ('studio_restore_receipt', 'SELECT,INSERT'),
              ('project_archive_receipt', 'SELECT,INSERT'),
              ('paper_stock_profile', 'SELECT'), ('paper_sheet_profile', 'SELECT'),
              ('project_operation_receipt', 'SELECT,INSERT'),
              ('idempotency_record', 'SELECT,INSERT,DELETE'),
              ('database_clock_watermark', 'SELECT'),
              ('mutation_recovery_record', 'SELECT,INSERT,UPDATE'),
              ('mutation_recovery_attempt', 'SELECT,INSERT,UPDATE'),
              ('auth_session', 'SELECT,INSERT,UPDATE'),
              ('pre_auth_session', 'SELECT,INSERT,UPDATE,DELETE'),
              ('rate_limit_bucket', 'SELECT,INSERT,UPDATE,DELETE'),
              ('password_reset_token', 'SELECT,INSERT,UPDATE'),
              ('email_verification_token', 'SELECT,INSERT,UPDATE'),
              ('auth_email_outbox', 'SELECT,INSERT,UPDATE,DELETE')
            )
            SELECT
              EXISTS (SELECT 1 FROM pg_roles WHERE rolname='makerverse_app'
                AND NOT rolcanlogin AND NOT rolsuper AND NOT rolcreatedb AND NOT rolcreaterole
                AND NOT rolreplication AND NOT rolbypassrls)
              AND NOT EXISTS (
                SELECT 1 FROM pg_shdepend d JOIN pg_roles r ON r.oid=d.refobjid
                WHERE d.refclassid='pg_authid'::regclass
                  AND (d.dbid=0 OR d.dbid=(SELECT oid FROM pg_database WHERE datname=current_database()))
                  AND ((d.deptype='o' AND r.rolname IN (current_user, 'makerverse_app'))
                    OR (d.deptype='a' AND r.rolname=current_user)))
              AND NOT has_database_privilege(current_user, current_database(), 'CREATE,TEMP')
              AND NOT has_database_privilege(current_user, current_database(), 'CONNECT WITH GRANT OPTION')
              AND NOT EXISTS (SELECT 1 FROM pg_namespace n
                WHERE n.nspname NOT LIKE 'pg_%' AND n.nspname <> 'information_schema'
                  AND has_schema_privilege(current_user, n.oid, 'CREATE,USAGE WITH GRANT OPTION'))
              AND NOT EXISTS (
                SELECT 1 FROM pg_class c JOIN pg_namespace n ON n.oid=c.relnamespace
                CROSS JOIN (VALUES ('SELECT'), ('INSERT'), ('UPDATE'), ('DELETE'),
                  ('TRUNCATE'), ('REFERENCES'), ('TRIGGER'), ('MAINTAIN')) p(privilege)
                LEFT JOIN allowed a ON n.nspname='public' AND a.name=c.relname
                WHERE c.relkind IN ('r','p','v','m','f')
                  AND n.nspname NOT LIKE 'pg_%' AND n.nspname <> 'information_schema'
                  AND NOT (p.privilege = ANY(string_to_array(coalesce(a.privileges, ''), ',')))
                  AND CASE WHEN p.privilege IN ('SELECT','INSERT','UPDATE','REFERENCES')
                    THEN has_any_column_privilege(current_user, c.oid, p.privilege)
                    ELSE has_table_privilege(current_user, c.oid, p.privilege) END)
              AND NOT EXISTS (SELECT 1 FROM pg_class c JOIN pg_namespace n ON n.oid=c.relnamespace
                WHERE c.relkind='S' AND n.nspname NOT LIKE 'pg_%' AND n.nspname <> 'information_schema'
                  AND has_sequence_privilege(current_user, c.oid, 'USAGE,SELECT,UPDATE'))
              AND NOT EXISTS (SELECT 1 FROM pg_class c JOIN pg_namespace n ON n.oid=c.relnamespace
                CROSS JOIN (VALUES ('SELECT'), ('INSERT'), ('UPDATE'), ('DELETE'), ('TRUNCATE'),
                  ('REFERENCES'), ('TRIGGER'), ('MAINTAIN')) p(privilege)
                WHERE c.relkind IN ('r','p','v','m','f') AND n.nspname NOT LIKE 'pg_%'
                  AND n.nspname <> 'information_schema'
                  AND CASE WHEN p.privilege IN ('SELECT','INSERT','UPDATE','REFERENCES')
                    THEN has_any_column_privilege(current_user, c.oid, p.privilege || ' WITH GRANT OPTION')
                    ELSE has_table_privilege(current_user, c.oid, p.privilege || ' WITH GRANT OPTION') END)
              AND NOT EXISTS (SELECT 1 FROM pg_proc p JOIN pg_namespace n ON n.oid=p.pronamespace
                WHERE n.nspname NOT LIKE 'pg_%' AND n.nspname <> 'information_schema'
                  AND has_function_privilege(current_user, p.oid, 'EXECUTE WITH GRANT OPTION'))
              AND NOT EXISTS (SELECT 1 FROM pg_proc p JOIN pg_namespace n ON n.oid=p.pronamespace
                WHERE p.prosecdef AND n.nspname NOT LIKE 'pg_%' AND n.nspname <> 'information_schema'
                  AND has_function_privilege(current_user, p.oid, 'EXECUTE')
                  AND NOT EXISTS (SELECT 1 FROM (VALUES
                    ('public.advance_database_clock_watermark(uuid,uuid)'),
                    ('public.cleanup_terminal_identity_records(integer)'),
                    ('public.permanently_delete_owned_project(uuid,uuid,bigint,boolean)'),
                    ('public.cleanup_expired_project_operation_receipts(integer)'),
                    ('public.cleanup_expired_project_revisions(timestamptz,integer)'),
                    ('public.enforce_project_revision_cap(timestamptz,integer,uuid)'),
                    ('public.allocate_cursor_nonce(text,bytea)')) f(signature)
                    WHERE to_regprocedure(f.signature)=p.oid))
            """;
    public PersistentAcceptanceValidator(Environment environment, DataSource dataSource) {
        String database = required(environment, "MAKERVERSE_ACCEPTANCE_DATABASE_NAME");
        String host = required(environment, "MAKERVERSE_ACCEPTANCE_DATABASE_HOST");
        String port = required(environment, "MAKERVERSE_ACCEPTANCE_DATABASE_PORT");
        String role = required(environment, "MAKERVERSE_ACCEPTANCE_DATABASE_ROLE");
        String url = required(environment, "spring.datasource.url");
        String user = required(environment, "spring.datasource.username");
        required(environment, "spring.datasource.password");
        if (!Arrays.equals(environment.getActiveProfiles(), new String[] {"persistent-acceptance"})
                || !validEndpoint(url, host, port, database) || !validRole(role) || !role.equals(user)
                || !validOrigin(required(environment, "makerverse.security.allowed-origin"))
                || !required(environment, "makerverse.security.allowed-origin").equals(
                        required(environment, "makerverse.email.public-origin"))
                || environment.getProperty("makerverse.migrations.run", Boolean.class, false)
                || environment.getProperty("spring.flyway.enabled", Boolean.class, false)
                || environment.getProperty("makerverse.paper.integration.enabled", Boolean.class, false)
                    != environment.getProperty("makerverse.v1.studios.enabled", Boolean.class, false)) {
            throw invalid("runtime configuration");
        }
        for (String feature : new String[] {"makerverse.book.calculation.enabled",
                "makerverse.book.persistence.enabled", "makerverse.book.export.enabled",
                "makerverse.brick.calculation.enabled", "makerverse.brick.persistence.enabled",
                "makerverse.brick.history.enabled", "makerverse.brick.export.enabled",
                "makerverse.projects.shell-creation-enabled", "makerverse.projects.detail-enabled",
                "makerverse.projects.rename-enabled", "makerverse.security.cursor.enabled",
                "makerverse.security.cursor.listing-enabled"}) {
            if (!environment.getProperty(feature, Boolean.class, false)) throw invalid(feature);
        }
        if (!environment.getProperty("makerverse.email.dispatch.enabled", Boolean.class, false)
                || !environment.getProperty("MAKERVERSE_SMTP_STARTTLS", Boolean.class, false)) {
            throw invalid("email TLS configuration");
        }
        for (String setting : new String[] {"spring.mail.host", "spring.mail.username", "spring.mail.password",
                "makerverse.email.from", "makerverse.email.outbox-key-id", "makerverse.email.outbox-key",
                "makerverse.security.csrf.active-key-id", "makerverse.security.csrf.active-key",
                "makerverse.security.rate-limit.hmac-key"}) required(environment, setting);
        try (var connection = dataSource.getConnection();
             var statement = connection.prepareStatement("SELECT current_database(), current_user, "
                     + "rolsuper, rolcreatedb, rolcreaterole, rolreplication, rolbypassrls, "
                     + "pg_has_role(current_user, 'makerverse_app', 'USAGE'), "
                     + "EXISTS (SELECT 1 FROM pg_roles r WHERE r.rolname NOT IN (current_user, 'makerverse_app') "
                     + "AND pg_has_role(current_user, r.oid, 'MEMBER')) "
                     + "FROM pg_roles WHERE rolname = current_user");
             var result = statement.executeQuery()) {
            if (!result.next() || !database.equals(result.getString(1)) || !role.equals(result.getString(2))
                    || result.getBoolean(3) || result.getBoolean(4) || result.getBoolean(5)
                    || result.getBoolean(6) || result.getBoolean(7) || !result.getBoolean(8)
                    || result.getBoolean(9)) {
                throw invalid("database identity or privileges");
            }
            try (var privileges = connection.prepareStatement(RESTRICTED_OBJECTS);
                 var restricted = privileges.executeQuery()) {
                if (!restricted.next() || !restricted.getBoolean(1)) {
                    throw invalid("database ownership or object privileges");
                }
            }
        } catch (SQLException unavailable) {
            // Driver exceptions may contain connection details.
            throw invalid("database identity query");
        }
    }

    static boolean validEndpoint(String url, String host, String port, String database) {
        if (!ProductionConfigurationValidator.validDatabaseUrl(url)
                || !"makerverse_acceptance".equals(database) || !port.matches("[1-9][0-9]{0,4}")
                || !host.matches("[a-zA-Z0-9.-]+")) return false;
        try {
            URI endpoint = URI.create(url.substring(5));
            int actualPort = endpoint.getPort() == -1 ? 5432 : endpoint.getPort();
            return actualPort <= 65535 && actualPort == Integer.parseInt(port)
                    && host.equalsIgnoreCase(endpoint.getHost()) && ("/" + database).equals(endpoint.getRawPath());
        } catch (IllegalArgumentException malformed) {
            return false;
        }
    }

    static boolean validRole(String role) {
        return role.matches("makerverse_acceptance_app(?:_[a-z0-9]+)?");
    }

    static boolean validOrigin(String value) {
        try {
            URI origin = URI.create(value);
            return "https".equals(origin.getScheme()) && origin.getHost() != null
                    && origin.getRawUserInfo() == null && origin.getRawQuery() == null
                    && origin.getRawFragment() == null && "".equals(origin.getRawPath())
                    && (origin.getPort() == -1 || (origin.getPort() > 0 && origin.getPort() <= 65535));
        } catch (IllegalArgumentException malformed) {
            return false;
        }
    }

    private static String required(Environment environment, String key) {
        String value = environment.getProperty(key);
        if (value == null || value.isBlank()) throw invalid(key);
        return value;
    }

    private static IllegalStateException invalid(String category) {
        return new IllegalStateException("Persistent acceptance configuration is invalid: " + category);
    }
}
