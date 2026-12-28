package com.makerverse.platform.brick;

import com.makerverse.brick.BrickCatalogueRelease;
import com.makerverse.brick.BrickDesign;
import com.makerverse.brick.BrickDesignAnalyzer;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Profile;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.jdbc.datasource.SingleConnectionDataSource;
import com.makerverse.platform.projects.BookMutationCoordinator;
import com.makerverse.platform.projects.ProjectArchiveGuard;
import java.sql.Connection;
import tools.jackson.databind.ObjectMapper;

import java.security.MessageDigest;
import java.sql.Timestamp;
import java.time.Instant;
import java.util.ArrayList;
import java.util.HexFormat;
import java.util.List;
import java.util.Objects;
import java.util.UUID;

/** Brick-only revision persistence. It shares core project identity tables but never calls Paper persistence. */
@Repository
@Profile({"makerverse-disposable-e2e", "persistent-acceptance", "production-studios"})
@ConditionalOnProperty(name = "makerverse.brick.persistence.enabled", havingValue = "true")
public class BrickProjectPersistence {
    private static final int REVISION_LIMIT = 100;
    private final JdbcTemplate jdbc;
    private final TransactionTemplate transactions;
    private final BrickCatalogueResolver catalogues;
    private final BrickSnapshotCodec codec;
    private final ObjectMapper mapper;
    private final BrickDesignAnalyzer analyzer = new BrickDesignAnalyzer();

    public BrickProjectPersistence(JdbcTemplate jdbc, TransactionTemplate transactions,
                                   BrickCatalogueResolver catalogues, ObjectMapper mapper) {
        this.jdbc = Objects.requireNonNull(jdbc);
        this.transactions = Objects.requireNonNull(transactions);
        this.catalogues = Objects.requireNonNull(catalogues);
        this.mapper = Objects.requireNonNull(mapper);
        this.codec = new BrickSnapshotCodec(mapper);
    }

    public SavedBrickRevision create(UUID ownerId, BrickDesign design, int catalogueVersion) {
        Objects.requireNonNull(ownerId); Objects.requireNonNull(design);
        BrickCatalogueRelease release = catalogues.resolve(BrickCatalogueRelease.T10_CANDIDATE_1, catalogueVersion);
        analyzer.assess(design, release);
        UUID projectId = UUID.randomUUID(), revisionId = UUID.randomUUID();
        return transactions.execute(status -> {
            jdbc.update("""
                    INSERT INTO project(id,owner_user_id,studio_type,name,created_at,updated_at,current_version,metadata_version)
                    VALUES (?,?, 'BRICK','Brick design',CURRENT_TIMESTAMP,CURRENT_TIMESTAMP,1,1)
                    """, projectId, ownerId);
            insertRevision(projectId, ownerId, revisionId, 1, design, release);
            return readOwned(ownerId, projectId, 1);
        });
    }

    public SavedBrickRevision save(UUID ownerId, UUID projectId, long expectedVersion,
                                   BrickDesign design, int catalogueVersion) {
        Objects.requireNonNull(ownerId); Objects.requireNonNull(projectId); Objects.requireNonNull(design);
        if (expectedVersion < 1) throw new IllegalArgumentException("expected version must be positive");
        BrickCatalogueRelease release = catalogues.resolve(BrickCatalogueRelease.T10_CANDIDATE_1, catalogueVersion);
        analyzer.assess(design, release);
        UUID revisionId = UUID.randomUUID();
        return transactions.execute(status -> {
            Long currentVersion = jdbc.query("""
                    SELECT current_version FROM project
                     WHERE id=? AND owner_user_id=? AND studio_type='BRICK' FOR UPDATE
                    """, rs -> rs.next() ? rs.getLong(1) : null, projectId, ownerId);
            if (currentVersion == null) throw new BrickProjectNotFoundException();
            if (currentVersion != expectedVersion) throw new BrickRevisionConflictException(expectedVersion, currentVersion);
            ProjectArchiveGuard.requireActive(jdbc, projectId);
            long nextVersion = Math.addExact(currentVersion, 1);
            insertRevision(projectId, ownerId, revisionId, nextVersion, design, release);
            int advanced = jdbc.update("""
                    UPDATE project SET current_version=?,updated_at=CURRENT_TIMESTAMP
                     WHERE id=? AND owner_user_id=? AND studio_type='BRICK' AND current_version=?
                    """, nextVersion, projectId, ownerId, expectedVersion);
            if (advanced != 1) throw new BrickRevisionConflictException(expectedVersion, currentVersion);
            enforceRetentionCap(projectId);
            return readOwned(ownerId, projectId, nextVersion);
        });
    }

    /** Same canonical write, on the mutation coordinator's fenced transaction. */
    public BookMutationCoordinator.Result writeSave(Connection connection, UUID ownerId, UUID projectId,
            long expectedVersion, BrickDesign design, int catalogueVersion) {
        var local = new BrickProjectPersistence(new JdbcTemplate(new SingleConnectionDataSource(connection, true)),
                transactions, catalogues, mapper);
        BrickCatalogueRelease release = catalogues.resolve(BrickCatalogueRelease.T10_CANDIDATE_1, catalogueVersion);
        analyzer.assess(design, release);
        Long current = local.jdbc.query("""
                SELECT current_version FROM project
                 WHERE id=? AND owner_user_id=? AND studio_type='BRICK' FOR UPDATE
                """, rs -> rs.next() ? rs.getLong(1) : null, projectId, ownerId);
        if (current == null) throw new BrickProjectNotFoundException();
        if (current != expectedVersion) throw new BrickRevisionConflictException(expectedVersion, current);
        ProjectArchiveGuard.requireActive(local.jdbc, projectId);
        long next = Math.addExact(current, 1);
        UUID revision = UUID.randomUUID();
        local.insertRevision(projectId, ownerId, revision, next, design, release);
        int changed = local.jdbc.update("""
                UPDATE project SET current_version=?,updated_at=CURRENT_TIMESTAMP
                 WHERE id=? AND owner_user_id=? AND studio_type='BRICK' AND current_version=?
                """, next, projectId, ownerId, expectedVersion);
        if (changed != 1) throw new BrickRevisionConflictException(expectedVersion, current);
        local.enforceRetentionCap(projectId);
        var saved = local.readOwned(ownerId, projectId, next);
        return new BookMutationCoordinator.Result(projectId, saved.revisionId(), next);
    }

    public SavedBrickRevision reopen(UUID ownerId, UUID projectId, long version) {
        Objects.requireNonNull(ownerId); Objects.requireNonNull(projectId);
        if (version < 1) throw new BrickProjectNotFoundException();
        return transactions.execute(status -> readOwned(ownerId, projectId, version));
    }

    /** Accepts one exact, owner-owned current-head snapshot for export while serializing against saves. */
    public SavedBrickRevision readCurrentForExport(UUID ownerId, UUID projectId, UUID revisionId) {
        Objects.requireNonNull(ownerId); Objects.requireNonNull(projectId); Objects.requireNonNull(revisionId);
        return transactions.execute(status -> {
            Long currentVersion = jdbc.query("""
                    SELECT current_version FROM project
                     WHERE id=? AND owner_user_id=? AND studio_type='BRICK' FOR UPDATE
                    """, rs -> rs.next() ? rs.getLong(1) : null, projectId, ownerId);
            if (currentVersion == null || currentVersion < 1) throw new BrickProjectNotFoundException();

            Long requestedVersion = jdbc.query("""
                    SELECT version FROM project_revision
                     WHERE id=? AND project_id=? AND owner_user_id=? AND studio_type='BRICK'
                    """, rs -> rs.next() ? rs.getLong(1) : null, revisionId, projectId, ownerId);
            if (requestedVersion == null) throw new BrickProjectNotFoundException();
            if (!requestedVersion.equals(currentVersion)) {
                UUID headRevisionId = jdbc.query("""
                        SELECT id FROM project_revision
                         WHERE project_id=? AND owner_user_id=? AND version=? AND studio_type='BRICK'
                        """, rs -> rs.next() ? rs.getObject(1, UUID.class) : null, projectId, ownerId, currentVersion);
                if (headRevisionId == null) throw new BrickSnapshotIntegrityException();
                throw new BrickExportRevisionStaleException(headRevisionId, currentVersion);
            }

            SavedBrickRevision accepted = readOwned(ownerId, projectId, currentVersion);
            if (!accepted.revisionId().equals(revisionId) || accepted.version() != currentVersion
                    || accepted.currentVersion() != currentVersion) throw new BrickSnapshotIntegrityException();
            return accepted;
        });
    }

    /** Reads immutable revision metadata for one owned Brick project and integrity-checks each revision. */
    public BrickRevisionHistory history(UUID ownerId, UUID projectId) {
        Objects.requireNonNull(ownerId); Objects.requireNonNull(projectId);
        return transactions.execute(status -> {
            Long currentVersion = jdbc.query("""
                    SELECT current_version FROM project
                     WHERE id=? AND owner_user_id=? AND studio_type='BRICK' FOR SHARE
                    """, rs -> rs.next() ? rs.getLong(1) : null, projectId, ownerId);
            if (currentVersion == null || currentVersion < 1) throw new BrickProjectNotFoundException();

            List<BrickRevisionMetadata> metadata = jdbc.query("""
                    SELECT r.id,r.version,r.created_at,c.catalogue_version,c.catalogue_release_id,c.catalogue_sha256
                      FROM project_revision r
                      LEFT JOIN brick_configuration c ON c.revision_id=r.id AND c.studio_type='BRICK'
                     WHERE r.project_id=? AND r.owner_user_id=? AND r.studio_type='BRICK'
                     ORDER BY r.version DESC,r.id ASC
                    """, (rs, row) -> {
                Integer catalogueVersion = (Integer) rs.getObject("catalogue_version");
                String releaseId = rs.getString("catalogue_release_id");
                byte[] digest = rs.getBytes("catalogue_sha256");
                if (catalogueVersion == null || releaseId == null || digest == null || digest.length != 32)
                    throw new BrickSnapshotIntegrityException();
                return new BrickRevisionMetadata(projectId, rs.getObject("id", UUID.class), rs.getLong("version"),
                        rs.getTimestamp("created_at").toInstant(), catalogueVersion, releaseId,
                        HexFormat.of().formatHex(digest), rs.getBytes("catalogue_sha256"));
            }, projectId, ownerId);
            if (metadata.isEmpty() || metadata.stream().noneMatch(item -> item.version() == currentVersion))
                throw new BrickSnapshotIntegrityException();

            List<BrickRevisionSummary> summaries = new ArrayList<>(metadata.size());
            for (BrickRevisionMetadata item : metadata) {
                SavedBrickRevision verified = readOwned(ownerId, projectId, item.version());
                BrickCatalogueRelease release = catalogues.resolve(item.catalogueReleaseId(), item.catalogueVersion());
                if (!verified.revisionId().equals(item.revisionId())
                        || verified.version() != item.version()
                        || verified.currentVersion() != currentVersion
                        || verified.catalogueVersion() != item.catalogueVersion()
                        || !verified.catalogueReleaseId().equals(item.catalogueReleaseId())
                        || !MessageDigest.isEqual(item.digestBytes(), release.contentSha256()))
                    throw new BrickSnapshotIntegrityException();
                summaries.add(new BrickRevisionSummary(item.revisionId(), item.version(), item.createdAt(),
                        item.catalogueReleaseId(), item.catalogueVersion(), item.catalogueDigest(),
                        item.version() == currentVersion));
            }
            return new BrickRevisionHistory(projectId, currentVersion, List.copyOf(summaries));
        });
    }

    private SavedBrickRevision readOwned(UUID ownerId, UUID projectId, long version) {
        return jdbc.query("""
                SELECT p.name,p.current_version,r.id,r.created_at,r.configuration_hash,r.canonical_snapshot,
                       c.catalogue_version,c.catalogue_release_id,c.catalogue_sha256,c.canonical_configuration
                  FROM project p
                  JOIN project_revision r ON r.project_id=p.id AND r.owner_user_id=p.owner_user_id
                       AND r.version=? AND r.studio_type='BRICK'
                  JOIN brick_configuration c ON c.revision_id=r.id AND c.studio_type='BRICK'
                 WHERE p.id=? AND p.owner_user_id=? AND p.studio_type='BRICK'
                """, rs -> {
            if (!rs.next()) throw new BrickProjectNotFoundException();
            String name = rs.getString("name");
            long current = rs.getLong("current_version");
            UUID revisionId = rs.getObject("id", UUID.class);
            Instant createdAt = rs.getTimestamp("created_at").toInstant();
            int catalogueVersion = rs.getInt("catalogue_version");
            String releaseId = rs.getString("catalogue_release_id");
            byte[] releaseDigest = rs.getBytes("catalogue_sha256");
            byte[] fingerprint = rs.getBytes("configuration_hash");
            byte[] snapshot = rs.getBytes("canonical_snapshot");
            byte[] config = rs.getBytes("canonical_configuration");
            if (rs.next()) throw new BrickSnapshotIntegrityException();
            if (releaseDigest == null || releaseDigest.length != 32) throw new BrickSnapshotIntegrityException();
            BrickCatalogueRelease release = catalogues.resolve(releaseId, catalogueVersion);
            if (!MessageDigest.isEqual(releaseDigest, release.contentSha256())) throw new BrickCatalogueReleaseException();
            BrickDesign restored = codec.decode(projectId, config, snapshot, fingerprint, catalogueVersion, releaseId);
            analyzer.assess(restored, release);
            return new SavedBrickRevision(projectId, name, current, version, revisionId, createdAt,
                    catalogueVersion, releaseId, HexFormat.of().formatHex(releaseDigest), restored);
        }, version, projectId, ownerId);
    }

    private void insertRevision(UUID projectId, UUID ownerId, UUID revisionId, long version,
                                BrickDesign design, BrickCatalogueRelease release) {
        BrickSnapshotCodec.Snapshot snapshot = codec.encode(projectId, design, release.version(), release.releaseId());
        byte[] releaseDigest = release.contentSha256();
        jdbc.update("""
                INSERT INTO project_revision(id,project_id,owner_user_id,version,studio_type,studio_schema_version,
                    derivation_version,template_code,template_version,created_at,configuration_hash,
                    canonical_profile,canonical_snapshot,profile_snapshots)
                VALUES (?,?,?,?,'BRICK',1,?,NULL,NULL,CURRENT_TIMESTAMP,?,'MAKERVERSE-CONFIG-CANON-1',?, '[]'::jsonb)
                """, revisionId, projectId, ownerId, version, BrickSnapshotCodec.DERIVATION_VERSION,
                snapshot.fingerprint(), snapshot.snapshot());
        jdbc.update("""
                INSERT INTO brick_configuration(revision_id,studio_type,catalogue_version,catalogue_release_id,
                    catalogue_sha256,canonical_configuration)
                VALUES (?,'BRICK',?,?,?,?)
                """, revisionId, release.version(), release.releaseId(), releaseDigest, snapshot.configuration());
    }

    private void enforceRetentionCap(UUID projectId) {
        Long count = jdbc.queryForObject("SELECT count(*) FROM project_revision WHERE project_id=?", Long.class, projectId);
        if (count == null || count <= REVISION_LIMIT) return;
        Timestamp boundary = jdbc.query("""
                SELECT watermark_at FROM database_clock_watermark
                 WHERE singleton AND lifecycle_state='ACTIVE'
                """, rs -> rs.next() ? rs.getTimestamp(1) : null);
        if (boundary == null) throw new BrickRevisionRetentionUnavailableException();
        Integer removed = jdbc.queryForObject(
                "SELECT public.enforce_project_revision_cap(?,?,?)", Integer.class, boundary, 500, projectId);
        Long after = jdbc.queryForObject("SELECT count(*) FROM project_revision WHERE project_id=?", Long.class, projectId);
        if (removed == null || after == null || after > REVISION_LIMIT) throw new BrickRevisionRetentionUnavailableException();
    }

    public record SavedBrickRevision(UUID projectId, String projectName, long currentVersion,
                                     long version, UUID revisionId, Instant createdAt, int catalogueVersion,
                                     String catalogueReleaseId, String catalogueDigest, BrickDesign design) { }
    public record BrickRevisionHistory(UUID projectId, long currentVersion, List<BrickRevisionSummary> revisions) { }
    public record BrickRevisionSummary(UUID revisionId, long version, Instant createdAt, String catalogueReleaseId,
                                       int catalogueVersion, String catalogueDigest, boolean current) { }
    private record BrickRevisionMetadata(UUID projectId, UUID revisionId, long version, Instant createdAt,
                                         int catalogueVersion, String catalogueReleaseId, String catalogueDigest,
                                         byte[] digestBytes) { }
}
