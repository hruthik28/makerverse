package com.makerverse.platform.assistance;

import java.sql.Connection;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.time.Instant;
import java.util.UUID;

/** Written in the same transaction as the resulting revision. */
public final class TemplateApplicationAudit {
    private TemplateApplicationAudit() { }

    public record Selection(String studio, String templateId, int templateVersion) { }
    public record Receipt(UUID operationId, UUID projectId, UUID revisionId, long revisionVersion,
                          String studio, String templateId, int templateVersion, String outcome, Instant appliedAt) { }

    public static void appendRestore(Connection connection, UUID owner, UUID operation, UUID project, long source,
            UUID revision, long version, String studio, Instant boundary) throws SQLException {
        try (var statement = connection.prepareStatement("""
                INSERT INTO studio_restore_receipt(owner_user_id,operation_id,project_id,source_version,
                    revision_id,revision_version,studio_type,restored_at) VALUES (?,?,?,?,?,?,?,?)
                """)) {
            statement.setObject(1, owner); statement.setObject(2, operation); statement.setObject(3, project);
            statement.setLong(4, source); statement.setObject(5, revision); statement.setLong(6, version);
            statement.setString(7, studio); statement.setTimestamp(8, Timestamp.from(boundary)); statement.executeUpdate();
        }
    }

    public static void append(Connection connection, UUID owner, UUID operation, UUID project, UUID revision,
                              long version, Selection selection, Instant boundary) throws SQLException {
        try (var statement = connection.prepareStatement("""
                INSERT INTO template_application_receipt(owner_user_id,operation_id,project_id,revision_id,
                    revision_version,studio_type,template_id,template_version,outcome,applied_at)
                VALUES (?,?,?,?,?,?,?,?,'APPLIED',?)
                """)) {
            statement.setObject(1, owner); statement.setObject(2, operation);
            statement.setObject(3, project); statement.setObject(4, revision); statement.setLong(5, version);
            statement.setString(6, selection.studio()); statement.setString(7, selection.templateId());
            statement.setInt(8, selection.templateVersion()); statement.setTimestamp(9, Timestamp.from(boundary));
            statement.executeUpdate();
        }
    }
}
