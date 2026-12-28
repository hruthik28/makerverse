package com.makerverse.platform.projects;

import org.springframework.jdbc.core.JdbcTemplate;
import java.sql.Connection;
import java.sql.SQLException;
import java.util.UUID;

/** Call after locking the project row, before changing its contents or metadata. */
public final class ProjectArchiveGuard {
    private ProjectArchiveGuard() { }
    public static final class Archived extends RuntimeException { }
    public static void requireActive(Connection connection, UUID project) throws SQLException {
        try (var query = connection.prepareStatement("SELECT 1 FROM project_archive_receipt WHERE project_id=?")) {
            query.setObject(1, project);
            try (var row = query.executeQuery()) { if (row.next()) throw new Archived(); }
        }
    }
    public static void requireActive(JdbcTemplate jdbc, UUID project) {
        Boolean archived = jdbc.query("SELECT EXISTS(SELECT 1 FROM project_archive_receipt WHERE project_id=?)",
                rs -> rs.next() && rs.getBoolean(1), project);
        if (Boolean.TRUE.equals(archived)) throw new Archived();
    }
}
