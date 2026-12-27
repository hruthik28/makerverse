package com.makerverse.platform.health;

import org.springframework.jdbc.core.ConnectionCallback;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;

import java.net.URI;
import java.sql.PreparedStatement;
import java.sql.ResultSet;

/** Reads metadata from the same connection pool used by application requests. */
@Service
public class RuntimeDatabaseIdentity {
    private static final String IDENTITY_SQL = """
            SELECT current_database() AS database_name, current_user AS role_name,
                   (SELECT ssl FROM pg_stat_ssl WHERE pid = pg_backend_pid()) AS server_tls,
                   r.rolsuper, r.rolcreatedb, r.rolcreaterole, r.rolreplication, r.rolbypassrls,
                   has_database_privilege(current_user, current_database(), 'CREATE') AS database_create,
                   has_schema_privilege(current_user, 'public', 'CREATE') AS public_create,
                   (SELECT count(*) FROM pg_class c JOIN pg_namespace n ON n.oid = c.relnamespace
                     WHERE n.nspname = 'public' AND c.relkind IN ('r', 'p')
                       AND has_table_privilege(current_user, c.oid, 'SELECT')) AS selectable_tables,
                   (SELECT count(*) FROM pg_class c JOIN pg_namespace n ON n.oid = c.relnamespace
                     WHERE n.nspname = 'public' AND c.relkind IN ('r', 'p')
                       AND has_table_privilege(current_user, c.oid, 'INSERT')) AS insertable_tables,
                   (SELECT count(*) FROM pg_class c JOIN pg_namespace n ON n.oid = c.relnamespace
                     WHERE n.nspname = 'public' AND c.relkind IN ('r', 'p')
                       AND has_table_privilege(current_user, c.oid, 'UPDATE')) AS updatable_tables,
                   (SELECT count(*) FROM pg_class c JOIN pg_namespace n ON n.oid = c.relnamespace
                     WHERE n.nspname = 'public' AND c.relkind IN ('r', 'p')
                       AND has_table_privilege(current_user, c.oid, 'DELETE')) AS deletable_tables,
                   (SELECT count(*) FROM pg_class c JOIN pg_namespace n ON n.oid = c.relnamespace
                     WHERE n.nspname = 'public' AND c.relkind IN ('r', 'p')
                       AND has_table_privilege(current_user, c.oid, 'TRUNCATE')) AS truncatable_tables
              FROM pg_roles r WHERE r.rolname = current_user
            """;
    private final JdbcTemplate jdbc;

    public RuntimeDatabaseIdentity(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    public record Identity(String connectionHost, String database, String role, Boolean serverTls,
                           boolean superuser, boolean createDatabase, boolean createRole,
                           boolean replication, boolean bypassRls, boolean databaseCreate,
                           boolean publicSchemaCreate, long selectableTables, long insertableTables,
                           long updatableTables, long deletableTables, long truncatableTables) {}

    public Identity inspect() {
        return jdbc.execute((ConnectionCallback<Identity>) connection -> {
            String url = connection.getMetaData().getURL();
            String host = hostOnly(url);
            try (PreparedStatement statement = connection.prepareStatement(IDENTITY_SQL);
                 ResultSet row = statement.executeQuery()) {
                if (!row.next()) {
                    throw new java.sql.SQLException("Database identity unavailable.");
                }
                return new Identity(host, row.getString("database_name"), row.getString("role_name"),
                        (Boolean) row.getObject("server_tls"), row.getBoolean("rolsuper"),
                        row.getBoolean("rolcreatedb"), row.getBoolean("rolcreaterole"),
                        row.getBoolean("rolreplication"), row.getBoolean("rolbypassrls"),
                        row.getBoolean("database_create"), row.getBoolean("public_create"),
                        row.getLong("selectable_tables"), row.getLong("insertable_tables"),
                        row.getLong("updatable_tables"), row.getLong("deletable_tables"),
                        row.getLong("truncatable_tables"));
            }
        });
    }

    static String hostOnly(String url) {
        if (url == null || !url.startsWith("jdbc:postgresql://")) return null;
        try {
            return URI.create(url.substring(5)).getHost();
        } catch (IllegalArgumentException invalid) {
            return null;
        }
    }
}
