package com.makerverse.platform.book;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Profile;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.support.TransactionTemplate;
import tools.jackson.databind.ObjectMapper;
import com.makerverse.platform.projects.BookMutationCoordinator;
import org.springframework.jdbc.datasource.SingleConnectionDataSource;
import java.sql.Connection;

import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.sql.Timestamp;
import java.time.Instant;
import java.math.BigDecimal;
import java.util.List;
import java.util.TreeMap;
import java.util.UUID;

/** Disposable Book revisions with owner isolation and optimistic concurrency. */
@Repository
@Profile("makerverse-disposable-e2e | (production & acceptance & makerverse-authorized-studio-writes)")
@ConditionalOnProperty(name = "makerverse.book.persistence.enabled", havingValue = "true")
public class BookProjectPersistence {
    private static final String DERIVATION = "BOOK-DIGITAL-1";
    private final JdbcTemplate jdbc;
    private final TransactionTemplate transactions;
    private final ObjectMapper mapper;

    public BookProjectPersistence(JdbcTemplate jdbc, TransactionTemplate transactions, ObjectMapper mapper) {
        this.jdbc = jdbc;
        this.transactions = transactions;
        this.mapper = mapper;
    }

    public BookMutationCoordinator.Result writeCreate(Connection connection, UUID owner,
            BookCalculationController.CalculationRequest config) {
        validate(config);
        BookProjectPersistence local = onConnection(connection);
        UUID project = UUID.randomUUID(), revision = UUID.randomUUID();
        local.jdbc.update("""
            INSERT INTO project(id,owner_user_id,studio_type,name,created_at,updated_at,current_version,metadata_version)
            VALUES (?,?,'BOOK','Book design',CURRENT_TIMESTAMP,CURRENT_TIMESTAMP,1,1)
            """, project, owner);
        local.insert(owner, project, revision, 1, config);
        if (!local.read(owner, project, 1).revisionId().equals(revision)) throw new IntegrityFailure();
        return new BookMutationCoordinator.Result(project, revision, 1);
    }

    public BookMutationCoordinator.Result writeSave(Connection connection, UUID owner, UUID project, long expected,
            BookCalculationController.CalculationRequest config) {
        validate(config);
        BookProjectPersistence local = onConnection(connection);
        Long current = local.current(owner, project);
        if (current == null) throw new NotFound();
        if (current != expected) throw new Conflict(current);
        long next = Math.addExact(current, 1);
        UUID revision = UUID.randomUUID();
        local.insert(owner, project, revision, next, config);
        int changed = local.jdbc.update("""
            UPDATE project SET current_version=?,updated_at=CURRENT_TIMESTAMP,metadata_version=metadata_version+1
             WHERE id=? AND owner_user_id=? AND studio_type='BOOK' AND current_version=?
            """, next, project, owner, expected);
        if (changed != 1) throw new Conflict(current);
        local.enforceRetentionCap(project);
        if (!local.read(owner, project, next).revisionId().equals(revision)) throw new IntegrityFailure();
        return new BookMutationCoordinator.Result(project, revision, next);
    }

    private BookProjectPersistence onConnection(Connection connection) {
        return new BookProjectPersistence(new JdbcTemplate(new SingleConnectionDataSource(connection, true)), null, mapper);
    }

    public byte[] requestIdentity(BookCalculationController.CalculationRequest config, Long expected) {
        validate(config);
        var request = new TreeMap<String, Object>();
        request.put("configuration", config);
        if (expected != null) request.put("expectedVersion", expected);
        return mapper.writeValueAsBytes(request);
    }

    public void requireOwned(UUID owner, UUID project) {
        if (!owns(owner, project)) throw new NotFound();
    }

    public boolean owns(UUID owner, UUID project) {
        Integer count = jdbc.queryForObject("SELECT count(*) FROM project WHERE id=? AND owner_user_id=? AND studio_type='BOOK'",
                Integer.class, project, owner);
        return count != null && count == 1;
    }

    public Saved reopen(UUID owner, UUID project, long version) {
        return transactions.execute(status -> read(owner, project, version));
    }

    public record RevisionSummary(UUID revisionId, long version, Instant createdAt, boolean current) { }
    public record RevisionHistory(UUID projectId, long currentVersion, List<RevisionSummary> revisions) { }

    public RevisionHistory history(UUID owner, UUID project) {
        return transactions.execute(status -> {
            Long head = jdbc.query("""
                SELECT current_version FROM project
                 WHERE id=? AND owner_user_id=? AND studio_type='BOOK' FOR SHARE
                """, rs -> rs.next() ? rs.getLong(1) : null, project, owner);
            if (head == null) throw new NotFound();
            List<Long> versions = jdbc.queryForList("""
                SELECT version FROM project_revision
                 WHERE project_id=? AND owner_user_id=? AND studio_type='BOOK'
                 ORDER BY version DESC LIMIT 101
                """, Long.class, project, owner);
            if (versions.isEmpty() || versions.size() > 100 || !versions.contains(head)) throw new IntegrityFailure();
            return new RevisionHistory(project, head, versions.stream().map(version -> {
                Saved saved;
                try { saved = read(owner, project, version); }
                catch (NotFound missingSubtype) { throw new IntegrityFailure(); }
                return new RevisionSummary(saved.revisionId(), version, saved.createdAt(), version.equals(head));
            }).toList());
        });
    }

    public Saved currentForExport(UUID owner, UUID project, UUID revision) {
        return transactions.execute(status -> {
            Long head = current(owner, project);
            if (head == null) throw new NotFound();
            Long version = jdbc.query("""
                SELECT version FROM project_revision WHERE id=? AND project_id=? AND owner_user_id=? AND studio_type='BOOK'
                """, rs -> rs.next() ? rs.getLong(1) : null, revision, project, owner);
            if (version == null) throw new NotFound();
            if (!version.equals(head)) throw new Conflict(head);
            Saved saved = read(owner, project, head);
            if (!saved.revisionId().equals(revision)) throw new IntegrityFailure();
            return saved;
        });
    }

    private Long current(UUID owner, UUID project) {
        return jdbc.query("""
            SELECT current_version FROM project WHERE id=? AND owner_user_id=? AND studio_type='BOOK' FOR UPDATE
            """, rs -> rs.next() ? rs.getLong(1) : null, project, owner);
    }

    private void enforceRetentionCap(UUID project) {
        Long count = jdbc.queryForObject("SELECT count(*) FROM project_revision WHERE project_id=?", Long.class, project);
        if (count == null || count <= 100) return;
        Timestamp boundary = jdbc.query("""
            SELECT watermark_at FROM database_clock_watermark WHERE singleton AND lifecycle_state='ACTIVE'
            """, rs -> rs.next() ? rs.getTimestamp(1) : null);
        if (boundary == null) throw new IntegrityFailure();
        jdbc.queryForObject("SELECT public.enforce_project_revision_cap(?,?,?)", Integer.class, boundary, 500, project);
        Long after = jdbc.queryForObject("SELECT count(*) FROM project_revision WHERE project_id=?", Long.class, project);
        if (after == null || after > 100) throw new IntegrityFailure();
    }

    private Saved read(UUID owner, UUID project, long version) {
        return jdbc.query("""
            SELECT p.name,p.current_version,r.id,r.created_at,r.configuration_hash,r.canonical_snapshot,
                   r.derivation_version,c.canonical_configuration
              FROM project p JOIN project_revision r ON r.project_id=p.id AND r.owner_user_id=p.owner_user_id
                   AND r.studio_type='BOOK' AND r.version=?
              JOIN book_configuration c ON c.revision_id=r.id AND c.studio_type='BOOK'
             WHERE p.id=? AND p.owner_user_id=? AND p.studio_type='BOOK'
            """, rs -> {
            if (!rs.next()) throw new NotFound();
            byte[] config = rs.getBytes("canonical_configuration");
            byte[] snapshot = rs.getBytes("canonical_snapshot");
            if (!DERIVATION.equals(rs.getString("derivation_version"))
                    || !MessageDigest.isEqual(config, snapshot)
                    || !MessageDigest.isEqual(hash(snapshot), rs.getBytes("configuration_hash"))) throw new IntegrityFailure();
            try {
                var envelope = mapper.readTree(snapshot);
                if (!"BOOK".equals(envelope.path("studio").asText())
                        || !DERIVATION.equals(envelope.path("derivationVersion").asText())
                        || envelope.path("studioSchemaVersion").asInt(-1) != 1
                        || !envelope.path("catalogueVersion").isNull()
                        || !envelope.path("template").isNull()
                        || !envelope.path("profileSnapshots").isArray()
                        || envelope.path("profileSnapshots").size() != 0) throw new IntegrityFailure();
                var input = mapper.readValue(mapper.writeValueAsBytes(envelope.path("configuration")),
                        BookCalculationController.CalculationRequest.class);
                validate(input);
                if (!MessageDigest.isEqual(snapshot, canonical(input))) throw new IntegrityFailure();
                return new Saved(project, rs.getString("name"), rs.getLong("current_version"), version,
                    rs.getObject("id", UUID.class), rs.getTimestamp("created_at").toInstant(), input);
            } catch (RuntimeException failure) {
                throw new IntegrityFailure();
            }
        }, version, project, owner);
    }

    private void insert(UUID owner, UUID project, UUID revision, long version,
                        BookCalculationController.CalculationRequest config) {
        byte[] bytes = canonical(config);
        if (bytes.length > 8192) throw new IllegalArgumentException("configuration too large");
        jdbc.update("""
            INSERT INTO project_revision(id,project_id,owner_user_id,version,studio_type,studio_schema_version,
                derivation_version,template_code,template_version,created_at,configuration_hash,
                canonical_profile,canonical_snapshot,profile_snapshots)
            VALUES (?,?,?,?,'BOOK',1,?,NULL,NULL,CURRENT_TIMESTAMP,?,'MAKERVERSE-CONFIG-CANON-1',?,'[]'::jsonb)
            """, revision, project, owner, version, DERIVATION, hash(bytes), bytes);
        jdbc.update("INSERT INTO book_configuration(revision_id,studio_type,canonical_configuration) VALUES (?,'BOOK',?)",
                revision, bytes);
    }

    private static void validate(BookCalculationController.CalculationRequest config) {
        BookCalculationController.configuration(config);
        BookCalculationController.margins(config.margins());
        BookCalculationController.design(config);
    }

    /** Sorted compact envelope with exact normalized decimal strings and no derived values. */
    private byte[] canonical(BookCalculationController.CalculationRequest input) {
        var configuration = new TreeMap<String, Object>();
        configuration.put("bindingType", input.bindingType());
        var margins = new TreeMap<String, String>();
        margins.put("bottomMm", decimal(input.margins().bottomMm()));
        margins.put("leftMm", decimal(input.margins().leftMm()));
        margins.put("rightMm", decimal(input.margins().rightMm()));
        margins.put("topMm", decimal(input.margins().topMm()));
        configuration.put("margins", margins);
        configuration.put("printedPageCount", input.printedPageCount());
        if (input.pageOrder() != null) configuration.put("pageOrder", input.pageOrder());
        configuration.put("sheetHeightMm", decimal(input.sheetHeightMm()));
        configuration.put("sheetWidthMm", decimal(input.sheetWidthMm()));
        configuration.put("signatureCapacity", input.signatureCapacity());
        configuration.put("stockThicknessMm", decimal(input.stockThicknessMm() == null ? "0.10" : input.stockThicknessMm()));
        configuration.put("trimHeightMm", decimal(input.trimHeightMm()));
        configuration.put("trimWidthMm", decimal(input.trimWidthMm()));
        var envelope = new TreeMap<String, Object>();
        envelope.put("catalogueVersion", null);
        envelope.put("configuration", configuration);
        envelope.put("derivationVersion", DERIVATION);
        envelope.put("profileSnapshots", List.of());
        envelope.put("studio", "BOOK");
        envelope.put("studioSchemaVersion", 1);
        envelope.put("template", null);
        return mapper.writeValueAsBytes(envelope);
    }

    private static String decimal(String value) {
        return new BigDecimal(value).stripTrailingZeros().toPlainString();
    }

    private static byte[] hash(byte[] bytes) {
        try { return MessageDigest.getInstance("SHA-256").digest(bytes); }
        catch (NoSuchAlgorithmException impossible) { throw new IllegalStateException(impossible); }
    }

    public record Saved(UUID projectId, String name, long currentVersion, long revisionVersion,
                        UUID revisionId, Instant createdAt, BookCalculationController.CalculationRequest configuration) { }
    public static final class NotFound extends RuntimeException { }
    public static final class IntegrityFailure extends RuntimeException { }
    public static final class Conflict extends RuntimeException {
        public final long currentVersion;
        Conflict(long currentVersion) { this.currentVersion = currentVersion; }
    }
}
