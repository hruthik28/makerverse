package com.makerverse.platform.projects;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/** Read-only project metadata listing. Every query is owner-scoped in SQL. */
@Repository
public class ProjectListingPersistence {
    private final JdbcTemplate jdbc;

    public ProjectListingPersistence(JdbcTemplate jdbc) { this.jdbc = jdbc; }

    public List<ProjectSummary> page(UUID owner, String query, String studio, String sort,
                                    boolean descending, ProjectCursor after, int take) {
        String column = switch (sort) {
            case "createdAt" -> "p.created_at";
            case "name" -> "p.name COLLATE \"C\"";
            default -> "p.updated_at";
        };
        String direction = descending ? "DESC" : "ASC";
        String comparator = descending ? "<" : ">";
        StringBuilder sql = new StringBuilder("""
                SELECT p.id,p.studio_type,p.name,p.created_at,p.updated_at,p.current_version,
                       r.id AS current_revision_id
                  FROM public.project p
             LEFT JOIN public.project_revision r ON r.project_id=p.id AND r.owner_user_id=p.owner_user_id
                       AND r.version=p.current_version
                 WHERE (p.owner_user_id=? OR EXISTS (
                       SELECT 1 FROM project_member m WHERE m.project_id=p.id AND m.user_id=?))
                   AND (p.current_version=0 OR r.id IS NOT NULL)
                """);
        java.util.ArrayList<Object> args = new java.util.ArrayList<>();
        args.add(owner); args.add(owner);
        if (studio != null) { sql.append(" AND p.studio_type=?"); args.add(studio); }
        if (query != null && !query.isEmpty()) { sql.append(" AND strpos(p.name,?)>0"); args.add(query); }
        if (after != null) {
            sql.append(" AND (").append(column).append(' ').append(comparator).append(" ? OR (")
                    .append(column).append(" = ? AND p.id ").append(comparator).append(" ?))");
            Object key = after.value() instanceof Instant instant ? java.sql.Timestamp.from(instant) : after.value();
            args.add(key); args.add(key); args.add(after.id());
        }
        sql.append(" ORDER BY ").append(column).append(' ').append(direction)
                .append(",p.id ").append(direction).append(" LIMIT ?");
        args.add(take);
        return jdbc.query(sql.toString(), (rs, row) -> map(rs), args.toArray());
    }

    /** Reads a single metadata projection; both identifiers are constrained in the database query. */
    public Optional<ProjectDetail> findOwned(UUID owner, UUID projectId) {
        return jdbc.query("""
                SELECT p.id,p.studio_type,p.name,p.created_at,p.updated_at,p.current_version,p.metadata_version
                  FROM public.project p
                  LEFT JOIN public.project_revision r ON r.project_id=p.id
                       AND r.owner_user_id=p.owner_user_id AND r.version=p.current_version
                 WHERE p.id=? AND (p.owner_user_id=? OR EXISTS (
                       SELECT 1 FROM project_member m WHERE m.project_id=p.id AND m.user_id=?))
                   AND (p.current_version=0 OR r.id IS NOT NULL)
                """, (rs, row) -> new ProjectDetail(rs.getObject("id", UUID.class), rs.getString("studio_type"),
                rs.getString("name"), rs.getTimestamp("created_at").toInstant(),
                rs.getTimestamp("updated_at").toInstant(), rs.getLong("current_version") == 0
                        ? "NOT_STARTED" : "HAS_SAVED_REVISION", rs.getLong("metadata_version")), projectId, owner, owner).stream().findFirst();
    }

    private static ProjectSummary map(ResultSet rs) throws SQLException {
        return new ProjectSummary(rs.getObject("id", UUID.class), rs.getString("studio_type"),
                rs.getString("name"), rs.getTimestamp("created_at").toInstant(),
                rs.getTimestamp("updated_at").toInstant(), rs.getLong("current_version"),
                rs.getObject("current_revision_id", UUID.class));
    }

    public record ProjectSummary(UUID id, String studio, String name, Instant createdAt,
                                 Instant updatedAt, long currentVersion, UUID currentRevisionId) { }
    public record ProjectDetail(UUID id, String studio, String name, Instant createdAt,
                                Instant updatedAt, String lifecycleState, long metadataVersion) { }
    public record ProjectCursor(Object value, UUID id) { }
}
