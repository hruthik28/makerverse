package com.makerverse.platform.projects;

import com.makerverse.paper.PaperCanvasDraft;
import com.makerverse.platform.persistence.DatabaseClockWatermark;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.node.ObjectNode;

import javax.sql.DataSource;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.time.format.ResolverStyle;
import java.time.Duration;
import java.time.Instant;
import java.math.BigDecimal;
import java.util.HexFormat;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

/** Internal OD-PAPER persistence path. It is deliberately not an HTTP capability. */
public final class PaperProjectPersistence {
    public static final String DERIVATION_VERSION = "PAPER-GEOMETRY-NET-1";
    public static final String CANONICAL_PROFILE = "MAKERVERSE-CONFIG-CANON-1";

    private final DatabaseClockWatermark clock;
    private final ProjectReceiptRetention receiptRetention;
    private final MutationRecoveryStore recovery = new MutationRecoveryStore();
    private final ObjectMapper mapper;
    private final DataSource dataSource;
    private static final DateTimeFormatter MUTATION_DEADLINE_FORMAT =
            DateTimeFormatter.ofPattern("uuuu-MM-dd'T'HH:mm:ss.SSSSSS'Z'")
                    .withResolverStyle(ResolverStyle.STRICT).withZone(ZoneOffset.UTC);

    public PaperProjectPersistence(DataSource dataSource, ObjectMapper mapper, Duration fenceWait) {
        this.clock = new DatabaseClockWatermark(dataSource, fenceWait);
        this.dataSource = Objects.requireNonNull(dataSource);
        this.mapper = Objects.requireNonNull(mapper);
        this.receiptRetention = new ProjectReceiptRetention(dataSource, fenceWait);
    }

    /** Creates an empty Paper project, first immutable revision, subtype and receipt atomically. */
    public CreatedProject create(UUID ownerId, UUID operationId, String name, String studio, String mutationNotAfter,
                                 UUID lineageId, UUID authorityEpoch) {
        Objects.requireNonNull(ownerId);
        Objects.requireNonNull(operationId);
        Objects.requireNonNull(name);
        if (!"PAPER".equals(studio)) throw new IllegalArgumentException("only the approved PAPER create tuple is supported");
        Instant deadline = parseDeadline(mutationNotAfter);
        byte[] requestHash = createRequestHash(name, studio, mutationNotAfter);
        PaperCanonicalizer.Result canonical = emptyPaperCanonical();
        UUID candidateProjectId = UUID.randomUUID();
        UUID candidateRevisionId = UUID.randomUUID();
        UUID candidateReceiptId = UUID.randomUUID();

        Optional<CreatedProject> legacyReplay = clock.inFencedTransaction(lineageId, authorityEpoch, (connection, boundary) -> {
            if (recovery.findCreate(connection, ownerId, operationId, true).isPresent()) return Optional.empty();
            ExistingReceipt old = findReceipt(connection, ownerId, operationId);
            if (old == null) return Optional.empty();
            if (!MessageDigest.isEqual(old.requestHash(), requestHash)) throw new OperationIdReusedException();
            if (old.deletedAt() != null) throw new ProjectRetiredException(old.expiresAt());
            return Optional.of(readOwnedProject(connection, ownerId, old.projectId())
                    .orElseThrow(RecoveryIntegrityException::new));
        });
        if (legacyReplay.isPresent()) return withReplay(legacyReplay.get());

        recovery.reserveCreate(ownerId, operationId, requestHash, deadline, clock, lineageId, authorityEpoch);
        return clock.withFencedSession(lineageId, authorityEpoch, session -> {
            MutationRecoveryStore.Intent intent = session.transaction((connection, boundary) ->
                    recovery.findCreate(connection, ownerId, operationId, true)
                            .orElseThrow(RecoveryIntegrityException::new));
            if (!intent.sameRequest(requestHash, deadline, "POST /projects", null, null))
                throw new OperationIdReusedException();

            ExistingReceipt existing = session.transaction((connection, boundary) -> findReceipt(connection, ownerId, operationId));
            if (existing != null) return withReplay(resolveReceipt(session, intent, ownerId, requestHash, existing));
            if (intent.state() == MutationRecoveryStore.State.COMMITTED) {
                if (!intent.notAfter().isAfter(session.eligibilityBoundary()))
                    throw new MutationWindowClosedException();
                throw new RecoveryIntegrityException();
            }
            if (intent.state() == MutationRecoveryStore.State.CLOSED_NOT_COMMITTED)
                throw new MutationIntentClosedException();
            if (intent.state() == MutationRecoveryStore.State.IN_PROGRESS
                    || intent.state() == MutationRecoveryStore.State.OUTCOME_UNKNOWN) {
                // The advisory fence excludes every prior Paper writer. No receipt after acquiring it proves
                // this admitted attempt did not commit; it must close rather than execute again.
                session.transaction((connection, boundary) -> {
                    recovery.markNotCommitted(connection, intent, intent.attemptCount(), boundary);
                    return null;
                });
                throw new MutationIntentClosedException();
            }
            if (!deadline.isAfter(session.eligibilityBoundary())) {
                session.transaction((connection, boundary) -> { recovery.closePrepared(connection, intent, boundary); return null; });
                throw new MutationIntentClosedException();
            }

            session.transaction((connection, boundary) -> { recovery.beginFirstAttempt(connection, intent, requestHash, boundary); return null; });
            try {
                return session.transaction((connection, boundary) -> {
                    insertProject(connection, candidateProjectId, ownerId, name, boundary);
                    insertRevision(connection, candidateRevisionId, candidateProjectId, ownerId, canonical, boundary);
                    insertEmptyPaperSubtype(connection, candidateRevisionId);
                    insertReceipt(connection, candidateReceiptId, ownerId, operationId, requestHash,
                            candidateProjectId, boundary);
                    recovery.markCommitted(connection, intent, 1, candidateProjectId, candidateRevisionId, 1, boundary);
                    return readOwnedProject(connection, ownerId, candidateProjectId)
                            .orElseThrow(PersistenceIntegrityException::new);
                });
            } catch (DatabaseClockWatermark.OutcomeUnknownException uncertain) {
                throw uncertain;
            } catch (RuntimeException knownRollback) {
                session.transaction((connection, boundary) -> { recovery.markNotCommitted(connection, intent, 1, boundary); return null; });
                throw knownRollback;
            }
        });
    }

    /** Internal owner-scoped Paper COPY. No HTTP route or runtime capability is registered for this method. */
    public CreatedProject copy(UUID ownerId, UUID sourceProjectId, JsonNode request, String mutationNotAfter,
                               UUID lineageId, UUID authorityEpoch) {
        Objects.requireNonNull(ownerId); Objects.requireNonNull(sourceProjectId); Objects.requireNonNull(request);
        CopyInput input = validateCopy(request);
        Instant deadline = parseDeadline(mutationNotAfter);
        String route = "POST /projects/" + sourceProjectId + "/copies";
        byte[] digest = copyRequestHash(request, mutationNotAfter, route);

        return clock.withFencedSession(lineageId, authorityEpoch, session -> {
            CopyPreflight preflight = session.transaction((connection, boundary) -> {
                lockCopySource(connection, ownerId, sourceProjectId);
                MutationRecoveryStore.Intent intent = recovery.findCopy(connection, ownerId, input.operationId, true)
                        .orElse(null);
                ExistingReceipt receipt = findReceipt(connection, ownerId, input.operationId, "COPY");
                if (intent == null && receipt != null) throw new RecoveryIntegrityException();
                if (intent == null) intent = recovery.reserveCopy(connection, ownerId,
                        input.operationId, sourceProjectId, digest, deadline, route, boundary);
                if (!intent.sameRequest(digest, deadline, route, null, sourceProjectId))
                    throw new OperationIdReusedException();
                return new CopyPreflight(intent, receipt);
            });
            MutationRecoveryStore.Intent intent = preflight.intent();
            if (preflight.receipt() != null)
                return resolveCopyReceipt(session, intent, ownerId, sourceProjectId, digest, preflight.receipt());
            if (intent.state() == MutationRecoveryStore.State.COMMITTED) {
                if (!intent.notAfter().isAfter(session.eligibilityBoundary()))
                    throw new MutationWindowClosedException();
                throw new RecoveryIntegrityException();
            }
            if (intent.state() == MutationRecoveryStore.State.CLOSED_NOT_COMMITTED)
                throw new MutationIntentClosedException();
            if (intent.state() == MutationRecoveryStore.State.IN_PROGRESS
                    || intent.state() == MutationRecoveryStore.State.OUTCOME_UNKNOWN) {
                session.transaction((connection, boundary) -> {
                    recovery.markNotCommitted(connection, intent, intent.attemptCount(), boundary);
                    return null;
                });
                throw new MutationIntentClosedException();
            }
            if (!deadline.isAfter(session.eligibilityBoundary())) {
                session.transaction((connection, boundary) -> {
                    recovery.closePrepared(connection, intent, boundary);
                    return null;
                });
                throw new MutationIntentClosedException();
            }

            session.transaction((connection, boundary) -> {
                recovery.beginFirstAttempt(connection, intent, digest, boundary);
                return null;
            });
            UUID destinationId = UUID.randomUUID();
            UUID revisionId = UUID.randomUUID();
            UUID receiptId = UUID.randomUUID();
            try {
                return session.transaction((connection, boundary) -> {
                    // Recheck the source under the same global fence immediately before the atomic write.
                    lockCopySource(connection, ownerId, sourceProjectId);
                    JsonNode snapshots = resolveProfiles(connection, input.saveInput());
                    PaperCanonicalizer.Result canonical = PaperCanonicalizer.canonicalizeWireDraft(
                            input.saveInput().configuration(), DERIVATION_VERSION, snapshots, null);
                    insertProject(connection, destinationId, ownerId, input.name(), boundary);
                    appendRevision(connection, destinationId, ownerId, revisionId, 1,
                            input.saveInput(), snapshots, canonical, boundary);
                    insertSaveSubtype(connection, revisionId, input.saveInput());
                    insertCopyReceipt(connection, receiptId, ownerId, input.operationId(), digest,
                            destinationId, boundary);
                    recovery.markCommitted(connection, intent, 1, destinationId, revisionId, 1, boundary);
                    return readOwnedProject(connection, ownerId, destinationId)
                            .orElseThrow(PersistenceIntegrityException::new);
                });
            } catch (DatabaseClockWatermark.OutcomeUnknownException uncertain) {
                throw uncertain;
            } catch (RuntimeException knownRollback) {
                session.transaction((connection, boundary) -> {
                    recovery.markNotCommitted(connection, intent, 1, boundary);
                    return null;
                });
                throw knownRollback;
            }
        });
    }

    /** Durable PREPARED COPY reservation for private recovery; does not create destination content. */
    public RecoveryResult prepareCopy(UUID ownerId, UUID sourceProjectId, JsonNode request,
                                      String mutationNotAfter, UUID lineageId, UUID authorityEpoch) {
        CopyInput input = validateCopy(request);
        Instant deadline = parseDeadline(mutationNotAfter);
        String route = "POST /projects/" + sourceProjectId + "/copies";
        byte[] digest = copyRequestHash(request, mutationNotAfter, route);
        return clock.withFencedSession(lineageId, authorityEpoch, session -> session.transaction((connection, boundary) -> {
            lockCopySource(connection, ownerId, sourceProjectId);
            MutationRecoveryStore.Intent intent = recovery.reserveCopy(connection, ownerId, input.operationId,
                    sourceProjectId, digest, deadline, route, boundary);
            if (!intent.sameRequest(digest, deadline, route, null, sourceProjectId))
                throw new OperationIdReusedException();
            return result(intent, null);
        }));
    }

    /** Reconciles a COPY under the same source-owner and database-clock fence used for admission. */
    public RecoveryResult reconcileCopy(UUID ownerId, UUID sourceProjectId, JsonNode request,
                                        String mutationNotAfter, UUID lineageId, UUID authorityEpoch) {
        CopyInput input = validateCopy(request);
        Instant deadline = parseDeadline(mutationNotAfter);
        String route = "POST /projects/" + sourceProjectId + "/copies";
        byte[] digest = copyRequestHash(request, mutationNotAfter, route);
        return clock.withFencedSession(lineageId, authorityEpoch, session -> session.transaction((connection, boundary) -> {
            lockCopySource(connection, ownerId, sourceProjectId);
            var found = recovery.findCopy(connection, ownerId, input.operationId, true);
            if (found.isEmpty()) return null;
            MutationRecoveryStore.Intent intent = found.get();
            if (!intent.sameRequest(digest, deadline, route, null, sourceProjectId))
                throw new OperationIdReusedException();
            ExistingReceipt receipt = findReceipt(connection, ownerId, input.operationId, "COPY");
            if (receipt != null) {
                if (!MessageDigest.isEqual(receipt.requestHash(), digest))
                    throw new RecoveryIntegrityException();
                if (intent.state() != MutationRecoveryStore.State.COMMITTED
                        || !Objects.equals(intent.resultProjectId(), receipt.projectId()))
                    throw new RecoveryIntegrityException();
                if (receipt.deletedAt() != null) return result(intent, null);
                CreatedProject destination = readOwnedProject(connection, ownerId, receipt.projectId())
                        .orElseThrow(RecoveryIntegrityException::new);
                if (!Objects.equals(intent.resultRevisionId(), destination.revisionId())
                        || !Objects.equals(intent.resultVersion(), destination.currentVersion()))
                    throw new RecoveryIntegrityException();
                return result(intent, destination);
            }
            return switch (intent.state()) {
                case PREPARED -> {
                    if (!boundary.isBefore(intent.notAfter())) {
                        recovery.closePrepared(connection, intent, boundary);
                        intent = recovery.findCopy(connection, ownerId, input.operationId, false)
                                .orElseThrow(RecoveryIntegrityException::new);
                    }
                    yield result(intent, null);
                }
                case IN_PROGRESS, OUTCOME_UNKNOWN -> {
                    recovery.markNotCommitted(connection, intent, intent.attemptCount(), boundary);
                    yield result(recovery.findCopy(connection, ownerId, input.operationId, false)
                            .orElseThrow(RecoveryIntegrityException::new), null);
                }
                case COMMITTED, CLOSED_NOT_COMMITTED -> result(intent, null);
            };
        }));
    }

    /** Persists an immutable PREPARED intent before any business mutation is dispatched. */
    public RecoveryResult prepareCreate(UUID ownerId, UUID operationId, String name, String studio,
                                        String mutationNotAfter, UUID lineageId, UUID authorityEpoch) {
        Objects.requireNonNull(ownerId);
        Objects.requireNonNull(operationId);
        Objects.requireNonNull(name);
        if (!"PAPER".equals(studio)) throw new IllegalArgumentException("only the approved PAPER create tuple is supported");
        Instant deadline = parseDeadline(mutationNotAfter);
        byte[] digest = createRequestHash(name, studio, mutationNotAfter);
        var intent = recovery.reserveCreate(ownerId, operationId, digest, deadline, clock, lineageId, authorityEpoch);
        return result(intent, null);
    }

    /** Owner-scoped reconciliation for a lost acknowledgement; never admits a new attempt. */
    public RecoveryResult reconcileCreate(UUID ownerId, UUID operationId, String name, String studio,
                                          String mutationNotAfter, UUID lineageId, UUID authorityEpoch) {
        if (!"PAPER".equals(studio)) throw new IllegalArgumentException("only the approved PAPER create tuple is supported");
        Instant deadline = parseDeadline(mutationNotAfter);
        byte[] digest = createRequestHash(name, studio, mutationNotAfter);
        return clock.withFencedSession(lineageId, authorityEpoch, session -> session.transaction((connection, boundary) -> {
            var optional = recovery.findCreate(connection, ownerId, operationId, true);
            if (optional.isEmpty()) return null;
            var intent = optional.get();
            if (!intent.sameRequest(digest, deadline, "POST /projects", null, null)) throw new OperationIdReusedException();
            ExistingReceipt receipt = findReceipt(connection, ownerId, operationId);
            if (receipt != null) {
                if (!MessageDigest.isEqual(receipt.requestHash(), digest)) {
                    if (intent.state() == MutationRecoveryStore.State.COMMITTED)
                        throw new RecoveryIntegrityException();
                    if (intent.state() == MutationRecoveryStore.State.IN_PROGRESS && intent.attemptCount() > 0) {
                        recovery.markUnknown(connection, intent, intent.attemptCount(), boundary);
                        intent = recovery.findCreate(connection, ownerId, operationId, false)
                                .orElseThrow(RecoveryIntegrityException::new);
                    } else if (intent.state() != MutationRecoveryStore.State.OUTCOME_UNKNOWN)
                        throw new RecoveryIntegrityException();
                    return result(intent, null);
                }
                // Receipt and committed result evidence are written in the same transaction.
                // A receipt paired with a nonterminal intent is corruption, not proof of success.
                if (intent.state() != MutationRecoveryStore.State.COMMITTED)
                    throw new RecoveryIntegrityException();
                if (receipt.deletedAt() != null) {
                    if (!Objects.equals(intent.resultProjectId(), receipt.projectId()))
                        throw new RecoveryIntegrityException();
                    return result(intent, null);
                }
                CreatedProject project = readOwnedProject(connection, ownerId, receipt.projectId())
                        .orElseThrow(RecoveryIntegrityException::new);
                if (!Objects.equals(intent.resultProjectId(), receipt.projectId())
                        || !Objects.equals(intent.resultProjectId(), project.projectId())
                        || !Objects.equals(intent.resultRevisionId(), project.revisionId())
                        || !Objects.equals(intent.resultVersion(), project.currentVersion())) {
                    throw new RecoveryIntegrityException();
                }
                return result(intent, project);
            }
            return switch (intent.state()) {
                case PREPARED -> {
                    if (!boundary.isBefore(intent.notAfter())) {
                        recovery.closePrepared(connection, intent, boundary);
                        intent = recovery.findCreate(connection, ownerId, operationId, false)
                                .orElseThrow(RecoveryIntegrityException::new);
                    }
                    yield result(intent, null);
                }
                case IN_PROGRESS, OUTCOME_UNKNOWN -> {
                    recovery.markNotCommitted(connection, intent, intent.attemptCount(), boundary);
                    yield result(recovery.findCreate(connection, ownerId, operationId, false)
                            .orElseThrow(RecoveryIntegrityException::new), null);
                }
                case COMMITTED, CLOSED_NOT_COMMITTED -> result(intent, null);
            };
        }));
    }

    private CreatedProject resolveReceipt(DatabaseClockWatermark.FencedSession session,
                                         MutationRecoveryStore.Intent intent, UUID owner,
                                         byte[] requestHash, ExistingReceipt receipt) {
        if (!MessageDigest.isEqual(receipt.requestHash(), requestHash)) throw new RecoveryIntegrityException();
        if (intent.state() != MutationRecoveryStore.State.COMMITTED) throw new RecoveryIntegrityException();
        if (receipt.deletedAt() != null) throw new ProjectRetiredException(receipt.expiresAt());
        if (!Objects.equals(intent.resultProjectId(), receipt.projectId()))
            throw new RecoveryIntegrityException();
        CreatedProject project = session.transaction((connection, boundary) -> readOwnedProject(connection, owner, receipt.projectId())
                .orElseThrow(RecoveryIntegrityException::new));
        if (!Objects.equals(intent.resultProjectId(), project.projectId())
                || !Objects.equals(intent.resultRevisionId(), project.revisionId())
                || !Objects.equals(intent.resultVersion(), project.currentVersion())) {
            throw new RecoveryIntegrityException();
        }
        return project;
    }

    private CreatedProject resolveCopyReceipt(DatabaseClockWatermark.FencedSession session,
                                               MutationRecoveryStore.Intent intent, UUID owner,
                                               UUID sourceProjectId, byte[] requestHash, ExistingReceipt receipt) {
        if (!MessageDigest.isEqual(receipt.requestHash(), requestHash)) throw new RecoveryIntegrityException();
        if (intent.state() != MutationRecoveryStore.State.COMMITTED
                || !Objects.equals(intent.sourceProjectId(), sourceProjectId)
                || !Objects.equals(intent.resultProjectId(), receipt.projectId()))
            throw new RecoveryIntegrityException();
        if (receipt.deletedAt() != null) throw new ProjectRetiredException(receipt.expiresAt());
        CreatedProject destination = session.transaction((connection, boundary) ->
                readOwnedProject(connection, owner, receipt.projectId()).orElseThrow(RecoveryIntegrityException::new));
        if (!Objects.equals(intent.resultRevisionId(), destination.revisionId())
                || !Objects.equals(intent.resultVersion(), destination.currentVersion()))
            throw new RecoveryIntegrityException();
        return destination;
    }

    private RecoveryResult result(MutationRecoveryStore.Intent intent, CreatedProject project) {
        return new RecoveryResult(intent.id(), intent.kind(), intent.operationId(), intent.notAfter(),
                intent.createdAt(), intent.stateChangedAt(), intent.attemptCount(), RecoveryState.valueOf(intent.state().name()),
                intent.resultProjectId(), intent.resultRevisionId(), intent.resultVersion(), project);
    }

    /** Owner-scoped exact readback; foreign and absent IDs are intentionally indistinguishable. */
    public Optional<CreatedProject> get(UUID ownerId, UUID projectId) {
        Objects.requireNonNull(ownerId);
        Objects.requireNonNull(projectId);
        try (var connection = dataSource.getConnection();
             var statement = connection.prepareStatement("""
                     SELECT p.id, p.studio_type, p.name, p.created_at, p.updated_at, p.metadata_version,
                            p.current_version, r.id, r.created_at, r.studio_schema_version,
                            r.derivation_version, r.canonical_profile, r.canonical_snapshot,
                            r.configuration_hash, r.profile_snapshots::text, pc.dimensions::text,
                            pc.null_fields,
                            num_nonnulls(r.template_code,r.template_version,pc.model_family,pc.stock_source,
                              pc.stock_profile_code,pc.stock_profile_version,pc.stock_category,pc.stock_name,
                              pc.stock_gsm,pc.stock_thickness,pc.stock_thickness_unit,pc.sheet_source,
                              pc.sheet_profile_code,pc.sheet_profile_version,pc.sheet_width,pc.sheet_height,
                              pc.sheet_unit,pc.sheet_orientation,pc.margin_top,pc.margin_right,pc.margin_bottom,
                              pc.margin_left,pc.margin_unit,pc.copy_count,pc.layout_adjustments)
                       FROM project p
                       JOIN project_revision r ON r.project_id=p.id AND r.version=p.current_version
                       JOIN paper_configuration pc ON pc.revision_id=r.id
                      WHERE p.owner_user_id=? AND p.id=? AND p.studio_type='PAPER'
                     """)) {
            statement.setObject(1, ownerId);
            statement.setObject(2, projectId);
            CreatedProject project;
            try (ResultSet row = statement.executeQuery()) {
                if(!row.next())return Optional.empty();project=decodeAndVerify(row);
            }
            assertSubtypeMatches(connection,project.revisionId(),project.configuration());return Optional.of(project);
        } catch (SQLException e) {
            throw new PersistenceUnavailableException(e);
        }
    }

    /** Internal owner-scoped lookup of one retained immutable revision; not an HTTP capability. */
    Optional<SavedRevision> getRevision(UUID ownerId, UUID projectId, UUID revisionId) {
        Objects.requireNonNull(ownerId);
        Objects.requireNonNull(projectId);
        Objects.requireNonNull(revisionId);
        try (Connection connection = dataSource.getConnection()) {
            connection.setReadOnly(true);
            connection.setTransactionIsolation(Connection.TRANSACTION_REPEATABLE_READ);
            connection.setAutoCommit(false);
            try {
                Long version;
                try (var statement = connection.prepareStatement("""
                        SELECT r.version
                          FROM project p
                          JOIN project_revision r
                            ON r.project_id=p.id AND r.owner_user_id=p.owner_user_id
                         WHERE p.owner_user_id=? AND p.id=? AND p.studio_type='PAPER' AND r.id=?
                        """)) {
                    statement.setObject(1, ownerId);
                    statement.setObject(2, projectId);
                    statement.setObject(3, revisionId);
                    try (ResultSet row = statement.executeQuery()) {
                        version = row.next() ? row.getLong(1) : null;
                    }
                }
                if (version == null) {
                    connection.commit();
                    return Optional.empty();
                }
                SavedRevision revision = readSavedRevision(
                        connection, ownerId, projectId, revisionId, version, false, null);
                connection.commit();
                return Optional.of(revision);
            } catch (SQLException | RuntimeException failure) {
                try {
                    connection.rollback();
                } catch (SQLException rollbackFailure) {
                    failure.addSuppressed(rollbackFailure);
                }
                throw failure;
            }
        } catch (SQLException e) {
            throw new PersistenceUnavailableException(e);
        }
    }

    /**
     * Persists one canonical Paper Canvas V2 revision through the existing
     * owner-scoped transaction and database-clock fence. V1 SAVE remains on its
     * original path; the schema version is deliberately part of the stored row.
     */
    public CanvasRevision saveCanvasV2(UUID ownerId, UUID projectId, JsonNode request,
                                       String mutationNotAfter, UUID lineageId, UUID authorityEpoch) {
        Objects.requireNonNull(ownerId); Objects.requireNonNull(projectId); Objects.requireNonNull(request);
        Instant deadline = parseDeadline(mutationNotAfter);
        CanvasInput input = validateCanvasV2(request);
        String route = "PUT /projects/" + projectId + "/canvas-v2";
        byte[] digest = canvasRequestHash(request, mutationNotAfter, route);
        PaperCanonicalizer.Result canonical = PaperCanvasV2RevisionAdapter.fromEditorConfiguration(input.configuration());
        byte[] snapshot = canonical.canonicalJson().getBytes(StandardCharsets.UTF_8);

        return clock.withFencedSession(lineageId, authorityEpoch, session -> session.transaction((c, boundary) -> {
            SaveHead head = lockSaveHead(c, ownerId, projectId);
            if (head == null) throw new ProjectNotFoundException();
            SavedReceipt existing = findSaveReceipt(c, ownerId, projectId, route, input.requestId());
            if (existing != null) {
                if (!MessageDigest.isEqual(existing.hash(), digest)) throw new IdempotencyKeyReusedException();
                if (!existing.expiresAt().isAfter(boundary)) throw new IdempotencyReceiptExpiredException();
                return readCanvasRevision(c, ownerId, projectId, existing.revisionId(), existing.version(), true,
                        existing.expiresAt());
            }
            if (head.version() != input.expectedVersion())
                throw new ExpectedVersionConflictException(input.expectedVersion(), head);
            if (!deadline.isAfter(boundary)) throw new MutationWindowClosedException();

            UUID revisionId = UUID.randomUUID();
            try {
                long nextVersion = head.version() + 1;
                appendCanvasRevision(c, projectId, ownerId, revisionId, nextVersion, canonical, boundary);
                insertEmptyPaperSubtype(c, revisionId);
                try (var update = c.prepareStatement(
                        "UPDATE project SET current_version=?, metadata_version=metadata_version+1, updated_at=? "
                                + "WHERE id=? AND owner_user_id=? AND current_version=?")) {
                    update.setLong(1, nextVersion); update.setTimestamp(2, java.sql.Timestamp.from(boundary));
                    update.setObject(3, projectId); update.setObject(4, ownerId); update.setLong(5, head.version());
                    if (update.executeUpdate() != 1) throw new ExpectedVersionConflictException(input.expectedVersion(), head);
                }
                UUID receiptId = UUID.randomUUID();
                try (var receipt = c.prepareStatement(
                                "INSERT INTO idempotency_record(id,user_id,route_key,request_id,request_hash,request_encoding_version,"
                                + "resource_id,result_version,result_revision_id,created_at,expires_at) VALUES (?,?,?,?,?,1,?,?,?,?,?)")) {
                    receipt.setObject(1, receiptId); receipt.setObject(2, ownerId); receipt.setString(3, route);
                    receipt.setObject(4, input.requestId()); receipt.setBytes(5, digest); receipt.setObject(6, projectId);
                    receipt.setLong(7, nextVersion); receipt.setObject(8, revisionId);
                    receipt.setTimestamp(9, java.sql.Timestamp.from(boundary));
                    receipt.setTimestamp(10, java.sql.Timestamp.from(boundary.plusSeconds(86400)));
                    receipt.executeUpdate();
                }
                return readCanvasRevision(c, ownerId, projectId, revisionId, nextVersion, false,
                        boundary.plusSeconds(86400));
            } catch (SQLException | RuntimeException failure) {
                // The enclosing fenced transaction rolls back all revision, head,
                // subtype and receipt writes together.
                throw failure;
            }
        }));
    }

    /** Owner-scoped exact read of a retained V2 revision by version. */
    public Optional<CanvasRevision> getCanvasRevision(UUID ownerId, UUID projectId, long version) {
        if (version < 1) throw new IllegalArgumentException("version must be positive");
        try (Connection c = dataSource.getConnection()) {
            c.setReadOnly(true); c.setTransactionIsolation(Connection.TRANSACTION_REPEATABLE_READ); c.setAutoCommit(false);
            try (var s = c.prepareStatement("SELECT id FROM project_revision WHERE project_id=? AND owner_user_id=? "
                    + "AND version=? AND studio_type='PAPER' AND studio_schema_version=2")) {
                s.setObject(1, projectId); s.setObject(2, ownerId); s.setLong(3, version);
                try (var r = s.executeQuery()) {
                    if (!r.next()) { c.commit(); return Optional.empty(); }
                    CanvasRevision result = readCanvasRevision(c, ownerId, projectId, r.getObject(1, UUID.class), version, false, null);
                    c.commit(); return Optional.of(result);
                }
            } catch (SQLException | RuntimeException failure) {
                try { c.rollback(); } catch (SQLException rollback) { failure.addSuppressed(rollback); }
                throw failure;
            }
        } catch (SQLException e) { throw new PersistenceUnavailableException(e); }
    }

    /** Returns the current V2 head only; callers can fall back to the V1 reader for V1 projects. */
    public Optional<CanvasRevision> getCanvasCurrentRevision(UUID ownerId, UUID projectId) {
        try (Connection c = dataSource.getConnection(); var s = c.prepareStatement(
                "SELECT r.id,r.version FROM project p JOIN project_revision r ON r.project_id=p.id "
                        + "AND r.owner_user_id=p.owner_user_id AND r.version=p.current_version "
                        + "WHERE p.id=? AND p.owner_user_id=? AND p.studio_type='PAPER' AND r.studio_schema_version=2")) {
            s.setObject(1, projectId); s.setObject(2, ownerId);
            try (var r = s.executeQuery()) {
                if (!r.next()) return Optional.empty();
                return Optional.of(readCanvasRevision(c, ownerId, projectId, r.getObject(1, UUID.class), r.getLong(2), false, null));
            }
        } catch (SQLException e) { throw new PersistenceUnavailableException(e); }
    }

    /** Owner-scoped immutable history projection; no head mutation or content rewrite occurs. */
    public List<CanvasRevision> listCanvasRevisions(UUID ownerId, UUID projectId) {
        try (Connection c = dataSource.getConnection(); var s = c.prepareStatement(
                "SELECT id,version FROM project_revision WHERE project_id=? AND owner_user_id=? AND studio_type='PAPER' "
                        + "AND studio_schema_version=2 ORDER BY version")) {
            s.setObject(1, projectId); s.setObject(2, ownerId);
            List<CanvasRevision> result = new java.util.ArrayList<>();
            try (var r = s.executeQuery()) {
                while (r.next()) result.add(readCanvasRevision(c, ownerId, projectId, r.getObject(1, UUID.class),
                        r.getLong(2), false, null));
            }
            return List.copyOf(result);
        } catch (SQLException e) { throw new PersistenceUnavailableException(e); }
    }

    private CanvasInput validateCanvasV2(JsonNode request) {
        if (!request.isObject() || !request.path("requestId").isTextual()
                || !request.path("expectedVersion").isIntegralNumber()
                || !request.path("expectedVersion").canConvertToLong()
                || !request.path("studioSchemaVersion").isIntegralNumber()
                || !request.path("studioSchemaVersion").canConvertToInt()
                || request.path("studioSchemaVersion").intValue() != 2
                || !PaperCanvasV2Codec.DERIVATION.equals(request.path("derivationVersion").asText()))
            throw new IllegalArgumentException("invalid Paper Canvas V2 envelope");
        requireKeys(request, Set.of("requestId", "expectedVersion", "studioSchemaVersion", "derivationVersion", "configuration"));
        UUID requestId;
        try { requestId = UUID.fromString(request.path("requestId").asText()); }
        catch (RuntimeException invalid) { throw new IllegalArgumentException("invalid requestId", invalid); }
        if (!requestId.toString().equals(request.path("requestId").asText()) || request.path("expectedVersion").longValue() < 1)
            throw new IllegalArgumentException("invalid request identity");
        JsonNode configuration = request.path("configuration");
        if (!configuration.isObject() || !"PAPER".equals(configuration.path("studio").asText()))
            throw new IllegalArgumentException("configuration.studio must be PAPER");
        return new CanvasInput(requestId, request.path("expectedVersion").longValue(), configuration);
    }

    private byte[] canvasRequestHash(JsonNode request, String deadline, String route) {
        ObjectNode envelope = mapper.createObjectNode(); envelope.set("body", request.deepCopy());
        envelope.put("notAfter", deadline); envelope.put("operation", "SAVE_CANVAS_V2"); envelope.put("route", route);
        envelope.put("version", 1);
        try { return MessageDigest.getInstance("SHA-256").digest(
                PaperCanonicalizer.canonicalizeRequestBody(envelope).getBytes(StandardCharsets.UTF_8)); }
        catch (NoSuchAlgorithmException e) { throw new IllegalStateException(e); }
    }

    private void appendCanvasRevision(Connection c, UUID project, UUID owner, UUID revision, long version,
                                      PaperCanonicalizer.Result canonical, Instant at) throws SQLException {
        try (var s = c.prepareStatement("INSERT INTO project_revision(id,project_id,owner_user_id,version,studio_type,"
                + "studio_schema_version,derivation_version,template_code,template_version,created_at,configuration_hash,"
                + "canonical_profile,canonical_snapshot,profile_snapshots) VALUES (?,?,?,?,'PAPER',2,?,NULL,NULL,?,?,?,?,?::jsonb)")) {
            s.setObject(1, revision); s.setObject(2, project); s.setObject(3, owner); s.setLong(4, version);
            s.setString(5, PaperCanvasV2Codec.DERIVATION); s.setTimestamp(6, java.sql.Timestamp.from(at));
            s.setBytes(7, canonical.sha256()); s.setString(8, CANONICAL_PROFILE);
            s.setBytes(9, canonical.canonicalJson().getBytes(StandardCharsets.UTF_8)); s.setString(10, "[]"); s.executeUpdate();
        }
    }

    private CanvasRevision readCanvasRevision(Connection c, UUID owner, UUID project, UUID revision, long version,
                                              boolean replay, Instant expiry) throws SQLException {
        String sql = "SELECT r.canonical_snapshot,r.configuration_hash,r.created_at,r.studio_schema_version,r.derivation_version,"
                + "p.name,p.created_at,p.updated_at,p.metadata_version,p.current_version,head.id "
                + "FROM project_revision r JOIN project p ON p.id=r.project_id AND p.owner_user_id=r.owner_user_id "
                + "JOIN project_revision head ON head.project_id=p.id AND head.owner_user_id=p.owner_user_id AND head.version=p.current_version "
                + "WHERE r.id=? AND r.project_id=? AND r.owner_user_id=? AND r.version=? AND r.studio_type='PAPER'";
        try (var s = c.prepareStatement(sql)) {
            s.setObject(1, revision); s.setObject(2, project); s.setObject(3, owner); s.setLong(4, version);
            try (var r = s.executeQuery()) {
                if (!r.next()) throw new PersistenceIntegrityException();
                byte[] snapshot = r.getBytes(1), fingerprint = r.getBytes(2);
                PaperCanvasDraft.Draft draft = PaperCanvasV2Codec.readRevision(snapshot, fingerprint);
                PaperCanonicalizer.Result canonical = PaperCanvasV2Codec.encode(draft);
                if (!MessageDigest.isEqual(snapshot, canonical.canonicalJson().getBytes(StandardCharsets.UTF_8))
                        || !MessageDigest.isEqual(fingerprint, canonical.sha256()) || r.getInt(4) != 2
                        || !PaperCanvasV2Codec.DERIVATION.equals(r.getString(5))) throw new PersistenceIntegrityException();
                JsonNode configuration = PaperCanvasV2RevisionAdapter.toEditorConfiguration(snapshot, fingerprint);
                ProjectProjection p = new ProjectProjection(project, "PAPER", r.getString(6), r.getTimestamp(7).toInstant(),
                        r.getTimestamp(8).toInstant(), r.getLong(9), r.getLong(10), r.getObject(11, UUID.class));
                return new CanvasRevision(project, revision, version, r.getTimestamp(3).toInstant(), configuration,
                        canonical.canonicalJson(), canonical.fingerprint(), replay, expiry, p);
            }
        } catch (IllegalArgumentException integrity) { throw new PersistenceIntegrityException(integrity); }
    }

    /** Internal owner-scoped SAVE. No HTTP controller is registered for this method. */
    public SavedRevision save(UUID ownerId, UUID projectId, JsonNode request, String mutationNotAfter,
                              UUID lineageId, UUID authorityEpoch) {
        Objects.requireNonNull(ownerId); Objects.requireNonNull(projectId); Objects.requireNonNull(request);
        Instant deadline = parseDeadline(mutationNotAfter);
        SaveInput input = validateSave(request);
        String route = "PUT /projects/" + projectId + "/configuration";
        byte[] digest = saveRequestHash(request, mutationNotAfter, route);
        return clock.withFencedSession(lineageId, authorityEpoch, session -> {
            SavePreflight preflight = session.transaction((c, boundary) -> {
                SaveHead head = lockSaveHead(c, ownerId, projectId);
                if (head == null) return null;
                SavedReceipt receipt=findSaveReceipt(c,ownerId,projectId,route,input.requestId);
                if(receipt!=null&&receipt.expiresAt.isAfter(boundary)){
                    if(!MessageDigest.isEqual(receipt.hash,digest))throw new IdempotencyKeyReusedException();
                    SavedRevision saved=readSavedRevision(c,ownerId,projectId,receipt.revisionId,receipt.version,true,receipt.expiresAt);
                    return new SavePreflight(null,saved);
                }
                if(head.version!=input.expectedVersion)throw new ExpectedVersionConflictException(input.expectedVersion, head);
                MutationRecoveryStore.Intent intent=recovery.reserveSave(c,ownerId,input.requestId,projectId,digest,deadline,route,boundary);
                return new SavePreflight(intent,null);
            });
            if (preflight == null) throw new ProjectNotFoundException();
            if(preflight.replay!=null)return preflight.replay;
            MutationRecoveryStore.Intent intent=preflight.intent;
            if (intent.state() == MutationRecoveryStore.State.COMMITTED) {
                if(intent.committedAt()==null||session.eligibilityBoundary().isBefore(intent.committedAt().plusSeconds(86400)))throw new RecoveryIntegrityException();
                throw new IdempotencyReceiptExpiredException();
            }
            if (intent.state() == MutationRecoveryStore.State.CLOSED_NOT_COMMITTED
                    )
                throw new MutationIntentClosedException();
            if(intent.state()==MutationRecoveryStore.State.IN_PROGRESS||intent.state()==MutationRecoveryStore.State.OUTCOME_UNKNOWN){
                session.transaction((c,boundary)->{recovery.markNotCommitted(c,intent,intent.attemptCount(),boundary);return null;});
                throw new MutationIntentClosedException();
            }
            if (!deadline.isAfter(session.eligibilityBoundary())) {
                session.transaction((c, boundary) -> { recovery.closePrepared(c, intent, boundary); return null; });
                throw new MutationWindowClosedException();
            }
            session.transaction((c, boundary) -> { recovery.beginFirstAttempt(c, intent, digest, boundary); return null; });
            UUID revisionId = UUID.randomUUID();
            UUID receiptId = UUID.randomUUID();
            try {
                return session.transaction((c, boundary) -> {
                    SaveHead locked = lockSaveHead(c, ownerId, projectId);
                    if (locked == null) throw new ProjectNotFoundException();
                    if (locked.version != input.expectedVersion) throw new ExpectedVersionConflictException(input.expectedVersion, locked);
                    JsonNode snapshots = resolveProfiles(c, input);
                    PaperCanonicalizer.Result canonical = PaperCanonicalizer.canonicalizeWireDraft(
                            input.configuration, DERIVATION_VERSION, snapshots, null);
                    long nextVersion = locked.version + 1;
                    appendRevision(c, projectId, ownerId, revisionId, nextVersion, input, snapshots, canonical, boundary);
                    insertSaveSubtype(c, revisionId, input);
                    try (var update = c.prepareStatement("UPDATE project SET current_version=?, metadata_version=metadata_version+1, updated_at=? WHERE id=? AND owner_user_id=? AND current_version=?")) {
                        update.setLong(1, nextVersion); update.setTimestamp(2, java.sql.Timestamp.from(boundary));
                        update.setObject(3, projectId); update.setObject(4, ownerId); update.setLong(5, locked.version);
                        if (update.executeUpdate() != 1) throw new ExpectedVersionConflictException(input.expectedVersion, locked);
                    }
                    try (var receipt = c.prepareStatement("INSERT INTO idempotency_record(id,user_id,route_key,request_id,request_hash,request_encoding_version,resource_id,result_version,result_revision_id,created_at,expires_at) VALUES (?,?,?,?,?,1,?,?,?,?,?)")) {
                        receipt.setObject(1, receiptId); receipt.setObject(2, ownerId); receipt.setString(3, route);
                        receipt.setObject(4, input.requestId); receipt.setBytes(5, digest); receipt.setObject(6, projectId);
                        receipt.setLong(7, nextVersion); receipt.setObject(8, revisionId);
                        receipt.setTimestamp(9, java.sql.Timestamp.from(boundary)); receipt.setTimestamp(10, java.sql.Timestamp.from(boundary.plusSeconds(86400)));
                        receipt.executeUpdate();
                    }
                    recovery.markCommitted(c, intent, 1, projectId, revisionId, nextVersion, boundary);
                    // The approved count cap is part of the same atomic SAVE commit. The
                    // database function skips revisions with still-live replay receipts.
                    try (var prune = c.prepareStatement(
                            "SELECT public.enforce_project_revision_cap(?, 500, ?)")) {
                        prune.setTimestamp(1, java.sql.Timestamp.from(boundary));
                        prune.setObject(2, projectId);
                        try (var result = prune.executeQuery()) {
                            if (!result.next()) throw new SQLException("revision cap enforcement returned no result");
                        }
                    }
                    return readSavedRevision(c, ownerId, projectId, revisionId, nextVersion, false, boundary.plusSeconds(86400));
                });
            } catch (DatabaseClockWatermark.OutcomeUnknownException uncertain) { throw uncertain; }
            catch (RuntimeException rolledBack) {
                session.transaction((c, boundary) -> { recovery.markNotCommitted(c, intent, 1, boundary); return null; });
                throw rolledBack;
            }
        });
    }

    /** Reconciles a SAVE identity using only the original body/deadline and the trusted fenced database boundary. */
    public SaveRecoveryResult reconcileSave(UUID ownerId,UUID projectId,JsonNode request,String mutationNotAfter,UUID lineageId,UUID authorityEpoch){
        SaveInput input=validateSave(request);Instant deadline=parseDeadline(mutationNotAfter);String route="PUT /projects/"+projectId+"/configuration";byte[] digest=saveRequestHash(request,mutationNotAfter,route);
        return clock.withFencedSession(lineageId,authorityEpoch,session->session.transaction((c,boundary)->{
            SaveHead head=lockSaveHead(c,ownerId,projectId);if(head==null)throw new ProjectNotFoundException();
            MutationRecoveryStore.Intent intent=recovery.findSave(c,ownerId,projectId,input.requestId,true).orElse(null);if(intent==null)return null;
            if(!intent.sameRequest(digest,deadline,route,projectId,null))throw new IdempotencyKeyReusedException();
            SavedReceipt receipt=findSaveReceipt(c,ownerId,projectId,route,input.requestId);
            if(receipt!=null&&receipt.expiresAt.isAfter(boundary)){
                if(!MessageDigest.isEqual(receipt.hash,digest))throw new RecoveryIntegrityException();
                if(intent.state()!=MutationRecoveryStore.State.COMMITTED||!Objects.equals(intent.resultRevisionId(),receipt.revisionId)||!Objects.equals(intent.resultVersion(),receipt.version))throw new RecoveryIntegrityException();
                SavedRevision result=readSavedRevision(c,ownerId,projectId,receipt.revisionId,receipt.version,true,receipt.expiresAt);
                return new SaveRecoveryResult(intent.id(),RecoveryState.COMMITTED,intent.attemptCount(),intent.resultRevisionId(),intent.resultVersion(),result);
            }
            return switch(intent.state()){
                case PREPARED->{if(!boundary.isBefore(intent.notAfter())){recovery.closePrepared(c,intent,boundary);yield new SaveRecoveryResult(intent.id(),RecoveryState.CLOSED_NOT_COMMITTED,0,null,null,null);}yield new SaveRecoveryResult(intent.id(),RecoveryState.PREPARED,0,null,null,null);}
                case IN_PROGRESS,OUTCOME_UNKNOWN->{recovery.markNotCommitted(c,intent,intent.attemptCount(),boundary);yield new SaveRecoveryResult(intent.id(),RecoveryState.CLOSED_NOT_COMMITTED,intent.attemptCount(),null,null,null);}
                case COMMITTED->{if(receipt!=null&& !MessageDigest.isEqual(receipt.hash,digest))throw new RecoveryIntegrityException();SavedRevision result=readSavedRevision(c,ownerId,projectId,intent.resultRevisionId(),intent.resultVersion(),true,receipt==null?null:receipt.expiresAt);yield new SaveRecoveryResult(intent.id(),RecoveryState.COMMITTED,intent.attemptCount(),intent.resultRevisionId(),intent.resultVersion(),result);}
                case CLOSED_NOT_COMMITTED->new SaveRecoveryResult(intent.id(),RecoveryState.CLOSED_NOT_COMMITTED,intent.attemptCount(),null,null,null);
            };
        }));
    }

    /** Durable PREPARED SAVE reservation for recovery/status handling; never writes project content. */
    public SaveRecoveryResult prepareSave(UUID ownerId,UUID projectId,JsonNode request,String mutationNotAfter,UUID lineageId,UUID authorityEpoch){
        SaveInput input=validateSave(request);Instant deadline=parseDeadline(mutationNotAfter);String route="PUT /projects/"+projectId+"/configuration";byte[] digest=saveRequestHash(request,mutationNotAfter,route);
        return clock.withFencedSession(lineageId,authorityEpoch,session->session.transaction((c,boundary)->{
            if(lockSaveHead(c,ownerId,projectId)==null)throw new ProjectNotFoundException();
            MutationRecoveryStore.Intent intent=recovery.reserveSave(c,ownerId,input.requestId,projectId,digest,deadline,route,boundary);
            if(!intent.sameRequest(digest,deadline,route,projectId,null))throw new IdempotencyKeyReusedException();
            return new SaveRecoveryResult(intent.id(),RecoveryState.valueOf(intent.state().name()),intent.attemptCount(),intent.resultRevisionId(),intent.resultVersion(),null);
        }));
    }

    /** Bounded owner-independent cleanup; classification and deletion share the trusted database-time fence. */
    public int cleanupExpiredSaveReceipts(UUID lineageId,UUID authorityEpoch,int limit){
        return receiptRetention.cleanupExpiredSaveReceipts(lineageId, authorityEpoch, limit);
    }

    SaveInput validateSave(JsonNode req) {
        if (!req.isObject() || !req.path("requestId").isTextual() || !req.path("expectedVersion").isIntegralNumber() || !req.path("expectedVersion").canConvertToLong()
                || req.path("expectedVersion").longValue() < 1 || !req.path("studioSchemaVersion").isIntegralNumber() || req.path("studioSchemaVersion").asInt() != 1
                || !DERIVATION_VERSION.equals(req.path("derivationVersion").asText())) throw new IllegalArgumentException("invalid SAVE envelope");
        if ((req.has("template") && !req.path("template").isNull()) || req.has("templateAction"))
            throw new IllegalArgumentException("template application is unavailable until approved baselines are materialized");
        try {
            requireKeys(req, Set.of("requestId","expectedVersion","studioSchemaVersion","derivationVersion","configuration","template"));
            UUID requestId = UUID.fromString(req.path("requestId").asText());
            if(!requestId.toString().equals(req.path("requestId").asText()))throw new IllegalArgumentException("requestId must be canonical lowercase UUID text");
            if(!req.path("studioSchemaVersion").isIntegralNumber())throw new IllegalArgumentException("studioSchemaVersion must be an integer");
            JsonNode cfg = req.path("configuration");
            if (!cfg.isObject() || !"PAPER".equals(cfg.path("studio").asText())) throw new IllegalArgumentException("configuration.studio must be PAPER");
            requireKeys(cfg, Set.of("studio","modelFamily","dimensions","stock","sheet","copies"));
            String family = cfg.has("modelFamily")?cfg.path("modelFamily").asText():null;
            if(family!=null&&!Set.of("CUBOID","CUBE","TRIANGULAR_PRISM","SQUARE_PYRAMID").contains(family))throw new IllegalArgumentException("unsupported Paper family");
            JsonNode dims = cfg.path("dimensions");JsonNode params=mapper.createObjectNode();var submitted=new java.util.HashSet<String>();
            if(!dims.isMissingNode()){
                if(family==null||!dims.isObject()||!"mm".equals(dims.path("unit").asText()))throw new IllegalArgumentException("dimensions require a supported family and unit mm");
                requireKeys(dims, Set.of("unit","parameters"));params=dims.path("parameters");if(!params.isObject())throw new IllegalArgumentException("dimensions.parameters must be an object");params.propertyNames().forEach(submitted::add);
                Set<String> familyFields = switch (family) {
                    case "CUBOID" -> Set.of("width", "depth", "height");
                    case "CUBE" -> Set.of("edge");
                    case "TRIANGULAR_PRISM" -> Set.of("a", "b", "c", "length");
                    case "SQUARE_PYRAMID" -> Set.of("baseEdge", "height");
                    default -> throw new IllegalArgumentException("unsupported Paper family");
                };
                if(submitted.isEmpty()||!familyFields.containsAll(submitted))throw new IllegalArgumentException("family parameters must contain supported fields");
                for(String key:submitted){JsonNode n=params.path(key);if(!n.isTextual()||n.asText().length()>16||!n.asText().matches("-?[0-9]+(\\.[0-9]+)?"))throw new IllegalArgumentException("invalid decimal token: "+key);BigDecimal value=new BigDecimal(n.asText());if(value.compareTo(BigDecimal.ONE)<0||value.compareTo(BigDecimal.valueOf(10000))>0||value.stripTrailingZeros().scale()>1)throw new IllegalArgumentException("geometry out of bounds: "+key);}
            }
            if ("TRIANGULAR_PRISM".equals(family)&&submitted.containsAll(Set.of("a","b","c"))) {
                BigDecimal a = new BigDecimal(params.path("a").asText()), b = new BigDecimal(params.path("b").asText()), c = new BigDecimal(params.path("c").asText());
                if (a.add(b).compareTo(c) <= 0 || a.add(c).compareTo(b) <= 0 || b.add(c).compareTo(a) <= 0) throw new IllegalArgumentException("triangle inequalities violated");
            }
            ObjectNode config = (ObjectNode) cfg.deepCopy();
            ObjectNode p = (ObjectNode) params.deepCopy();
            for (String key : submitted) p.put(key, new BigDecimal(params.path(key).asText()).stripTrailingZeros().toPlainString());
            if(!dims.isMissingNode())((ObjectNode) config.path("dimensions")).set("parameters", p);
            if(config.path("stock").isObject()&&config.path("stock").path("source").asText().equals("CUSTOM")&&config.path("stock").path("thickness").isObject()){
                ObjectNode thickness=(ObjectNode)config.path("stock").path("thickness");thickness.put("value",new BigDecimal(thickness.path("value").asText()).stripTrailingZeros().toPlainString());
            }
            Integer copies = null;
            if (cfg.has("copies")) {
                JsonNode copiesNode = cfg.path("copies");
                if (!copiesNode.isIntegralNumber() || !copiesNode.canConvertToInt()
                        || copiesNode.intValue() < 1 || copiesNode.intValue() > 100)
                    throw new IllegalArgumentException("copies must be an integer from 1 through 100");
                copies = copiesNode.intValue();
            }
            validateStock(cfg.path("stock"));
            validateSheet(cfg.path("sheet"));
            return new SaveInput(requestId, req.path("expectedVersion").longValue(), config, family,
                    cfg.path("stock").deepCopy(), cfg.path("sheet").deepCopy(), copies,
                    cfg.has("stock") && cfg.path("stock").isNull());
        } catch (IllegalArgumentException e) { throw e; }
        catch (Exception e) { throw new IllegalArgumentException("invalid SAVE request", e); }
    }

    private void requireKeys(JsonNode node,Set<String> allowed){
        var names=new java.util.HashSet<String>();node.propertyNames().forEach(names::add);
        if(!allowed.containsAll(names))throw new IllegalArgumentException("unknown field in SAVE request");
    }

    private void validateStock(JsonNode stock) {
        if (stock.isMissingNode() || stock.isNull()) return;
        if (!stock.isObject()) throw new IllegalArgumentException("stock must be an object or null");
        switch (stock.path("source").asText()) {
            case "PROFILE" -> {
                requireKeys(stock,Set.of("source","profile"));requireKeys(stock.path("profile"),Set.of("code","version"));
                if (!stock.path("profile").isObject() || !stock.path("profile").path("code").isTextual()
                        || !stock.path("profile").path("version").isIntegralNumber() || !stock.path("profile").path("version").canConvertToInt()
                        || stock.path("profile").path("version").intValue() < 1)
                    throw new IllegalArgumentException("stock profile requires a pinned code and version");
            }
            case "CUSTOM" -> {
                requireKeys(stock,Set.of("source","category","name","gsm","thickness"));
                if (!Set.of("PAPER", "CARD").contains(stock.path("category").asText())
                        || !stock.path("gsm").isTextual()) throw new IllegalArgumentException("custom stock requires category and gsm");
                decimal(stock.path("gsm"), BigDecimal.valueOf(20), BigDecimal.valueOf(500), false, "stock.gsm");
                if (stock.has("name") && !stock.path("name").isTextual())
                    throw new IllegalArgumentException("custom stock name is invalid");
                if (stock.has("thickness")) {
                    JsonNode thickness = stock.path("thickness");
                    requireKeys(thickness,Set.of("value","unit"));
                    if (!"mm".equals(thickness.path("unit").asText())) throw new IllegalArgumentException("custom stock thickness unit must be mm");
                    decimal(thickness.path("value"), new BigDecimal("0.01"), new BigDecimal("5.00"), false, "stock.thickness.value");
                }
            }
            default -> throw new IllegalArgumentException("stock source must be PROFILE or CUSTOM");
        }
    }

    private void validateSheet(JsonNode sheet) {
        if (sheet.isMissingNode()) return;
        if (!sheet.isObject()) throw new IllegalArgumentException("sheet must be an object");
        String source = sheet.path("source").asText();
        requireKeys(sheet,source.equals("PROFILE")?Set.of("source","profile","orientation","margins"):Set.of("source","width","height","unit","orientation","margins"));
        if(sheet.has("unit")&&(!"CUSTOM".equals(source)||!"mm".equals(sheet.path("unit").asText())))throw new IllegalArgumentException("sheet unit is only permitted as mm for custom sheets");
        if (sheet.has("orientation") && !Set.of("PORTRAIT", "LANDSCAPE").contains(sheet.path("orientation").asText()))
            throw new IllegalArgumentException("sheet orientation is invalid");
        if (sheet.has("margins")) {
            JsonNode margins = sheet.path("margins");
            if (!margins.isObject() || !"mm".equals(margins.path("unit").asText())) throw new IllegalArgumentException("margins require unit mm");
            requireKeys(margins,Set.of("unit","top","right","bottom","left"));
            int edges = 0;
            for (String edge : new String[]{"top", "right", "bottom", "left"}) if (margins.has(edge)) {
                decimal(margins.path(edge), BigDecimal.ZERO, BigDecimal.valueOf(100), false, "sheet.margins." + edge);
                edges++;
            }
            if (edges == 0 || margins.size() != edges + 1) throw new IllegalArgumentException("margins require at least one edge and no unknown fields");
        }
        if (source.equals("PROFILE")) {
            requireKeys(sheet.path("profile"),Set.of("code","version"));
            if (!sheet.path("profile").isObject() || !sheet.path("profile").path("code").isTextual()
                    || !sheet.path("profile").path("version").isIntegralNumber() || !sheet.path("profile").path("version").canConvertToInt()
                    || sheet.path("profile").path("version").intValue() < 1)
                throw new IllegalArgumentException("sheet profile requires a pinned code and version");
        } else if (source.equals("CUSTOM")) {
            boolean hasDimension = sheet.has("width") || sheet.has("height");
            if (hasDimension && !"mm".equals(sheet.path("unit").asText())) throw new IllegalArgumentException("custom sheet dimensions require unit mm");
            for (String dim : new String[]{"width", "height"}) if (sheet.has(dim))
                decimal(sheet.path(dim), BigDecimal.ONE, BigDecimal.valueOf(1200), false, "sheet." + dim);
        } else throw new IllegalArgumentException("sheet source must be PROFILE or CUSTOM");
    }

    private BigDecimal decimal(JsonNode token, BigDecimal min, BigDecimal max, boolean tenths, String field) {
        if (!token.isTextual() || token.asText().length() > 16 || !token.asText().matches("-?[0-9]+(\\.[0-9]+)?"))
            throw new IllegalArgumentException("invalid decimal token: " + field);
        BigDecimal value = new BigDecimal(token.asText());
        if (value.compareTo(min) < 0 || value.compareTo(max) > 0 || (tenths && value.scale() > 1))
            throw new IllegalArgumentException("decimal out of bounds: " + field);
        return value;
    }

    private byte[] saveRequestHash(JsonNode request, String deadline, String route) {
        ObjectNode envelope = mapper.createObjectNode(); envelope.set("body", request.deepCopy());
        envelope.put("notAfter", deadline); envelope.put("operation", "SAVE"); envelope.put("route", route); envelope.put("version", 1);
        try { return MessageDigest.getInstance("SHA-256").digest(PaperCanonicalizer.canonicalizeRequestBody(envelope).getBytes(StandardCharsets.UTF_8)); }
        catch (NoSuchAlgorithmException e) { throw new IllegalStateException(e); }
    }

    private SaveHead lockSaveHead(Connection c, UUID owner, UUID project) throws SQLException {
        try (var s = c.prepareStatement("SELECT p.current_version,r.id,r.configuration_hash FROM project p JOIN project_revision r ON r.project_id=p.id AND r.owner_user_id=p.owner_user_id AND r.version=p.current_version WHERE p.id=? AND p.owner_user_id=? AND p.studio_type='PAPER' FOR UPDATE OF p")) {
            s.setObject(1, project); s.setObject(2, owner); try (var r=s.executeQuery()) { return r.next()?new SaveHead(r.getLong(1),r.getObject(2,UUID.class),"sha256:"+HexFormat.of().formatHex(r.getBytes(3))):null; }
        }
    }
    private SavedReceipt findSaveReceipt(Connection c, UUID owner, UUID project, String route, UUID request) throws SQLException {
        // Receipt rows are immutable and the runtime role deliberately lacks UPDATE.
        // lockSaveHead already serializes SAVE deliveries for this project.
        try (var s=c.prepareStatement("SELECT request_hash,result_revision_id,result_version,expires_at FROM idempotency_record WHERE user_id=? AND resource_id=? AND route_key=? AND request_id=?")) {
            s.setObject(1,owner);s.setObject(2,project);s.setString(3,route);s.setObject(4,request);
            try(var r=s.executeQuery()){return r.next()?new SavedReceipt(r.getBytes(1),r.getObject(2,UUID.class),r.getLong(3),r.getTimestamp(4).toInstant()):null;}
        }
    }
    private JsonNode resolveProfiles(Connection c, SaveInput in) throws SQLException {
        var out = mapper.createArrayNode();
        JsonNode stock = in.stock, sheet = in.sheet;
        if (stock.isObject() && "PROFILE".equals(stock.path("source").asText())) {
            String code = stock.path("profile").path("code").asText(); int version = stock.path("profile").path("version").asInt();
            try (var s = c.prepareStatement("SELECT category,gsm,thickness,thickness_unit FROM paper_stock_profile WHERE profile_code=? AND profile_version=?")) {
                s.setString(1, code); s.setInt(2, version);
                try (var r = s.executeQuery()) {
                    if (!r.next()) throw new IllegalArgumentException("unknown MATERIAL profile pin");
                    ObjectNode o=mapper.createObjectNode(); o.put("kind","MATERIAL");o.put("code",code);o.put("version",version);
                    ObjectNode v=o.putObject("values");v.put("category",r.getString(1));v.put("gsm",r.getBigDecimal(2).stripTrailingZeros().toPlainString());
                    var t=r.getBigDecimal(3);if(t!=null){ObjectNode thickness=v.putObject("thickness");thickness.put("unit",r.getString(4));thickness.put("value",t.stripTrailingZeros().toPlainString());}out.add(o);
                }
            }
        }
        if (sheet.isObject() && "PROFILE".equals(sheet.path("source").asText())) {
            String code=sheet.path("profile").path("code").asText();int version=sheet.path("profile").path("version").asInt();
            try(var s=c.prepareStatement("SELECT width,height,unit,supported_orientations FROM paper_sheet_profile WHERE profile_code=? AND profile_version=?")){
                s.setString(1,code);s.setInt(2,version);try(var r=s.executeQuery()){
                    if(!r.next())throw new IllegalArgumentException("unknown SHEET profile pin");
                    String[] orientations=(String[])r.getArray(4).getArray();
                    if(sheet.has("orientation")&&!java.util.Arrays.asList(orientations).contains(sheet.path("orientation").asText()))throw new IllegalArgumentException("orientation is unsupported by pinned sheet profile");
                    ObjectNode o=mapper.createObjectNode();o.put("kind","SHEET");o.put("code",code);o.put("version",version);ObjectNode v=o.putObject("values");
                    v.put("width",r.getBigDecimal(1).stripTrailingZeros().toPlainString());v.put("height",r.getBigDecimal(2).stripTrailingZeros().toPlainString());v.put("unit",r.getString(3));var a=v.putArray("orientations");for(String x:orientations)a.add(x);out.add(o);
                }
            }
        }
        return out;
    }
    private void appendRevision(Connection c, UUID project, UUID owner, UUID revision, long version, SaveInput in, JsonNode snapshots, PaperCanonicalizer.Result canonical, Instant at) throws SQLException {
        try(var s=c.prepareStatement("INSERT INTO project_revision(id,project_id,owner_user_id,version,studio_type,studio_schema_version,derivation_version,template_code,template_version,created_at,configuration_hash,canonical_profile,canonical_snapshot,profile_snapshots) VALUES (?,?,?,?,'PAPER',1,?,NULL,NULL,?,?,?,?,?::jsonb)")){s.setObject(1,revision);s.setObject(2,project);s.setObject(3,owner);s.setLong(4,version);s.setString(5,DERIVATION_VERSION);s.setTimestamp(6,java.sql.Timestamp.from(at));s.setBytes(7,canonical.sha256());s.setString(8,CANONICAL_PROFILE);s.setBytes(9,canonical.canonicalJson().getBytes(StandardCharsets.UTF_8));s.setString(10,snapshots.toString());s.executeUpdate();}
    }
    private void insertSaveSubtype(Connection c, UUID revision, SaveInput in) throws SQLException {
        String sql = "INSERT INTO paper_configuration(revision_id,studio_type,model_family,dimensions,stock_source,stock_profile_code,stock_profile_version,stock_category,stock_name,stock_gsm,stock_thickness,stock_thickness_unit,sheet_source,sheet_profile_code,sheet_profile_version,sheet_width,sheet_height,sheet_unit,sheet_orientation,margin_top,margin_right,margin_bottom,margin_left,margin_unit,copy_count,null_fields) VALUES (?,'PAPER',?,?::jsonb,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?)";
        try (var s = c.prepareStatement(sql)) {
            int i=1; s.setObject(i++,revision);s.setString(i++,in.family);s.setString(i++,in.configuration.has("dimensions")?in.configuration.path("dimensions").toString():"{}");
            JsonNode stock=in.stock,sheet=in.sheet;
            boolean stockProfile=stock.isObject()&&"PROFILE".equals(stock.path("source").asText());
            boolean stockCustom=stock.isObject()&&"CUSTOM".equals(stock.path("source").asText());
            s.setString(i++,stock.isObject()?stock.path("source").asText():null);
            s.setString(i++,stockProfile?stock.path("profile").path("code").asText():null);
            nullableInt(s,i++,stockProfile?stock.path("profile").path("version").intValue():null);
            s.setString(i++,stockCustom?stock.path("category").asText():null);
            s.setString(i++,stockCustom&&stock.has("name")?stock.path("name").asText():null);
            nullableDecimal(s,i++,stockCustom?stock.path("gsm"):null);
            nullableDecimal(s,i++,stockCustom?stock.path("thickness").path("value"):null);
            s.setString(i++,stockCustom&&stock.has("thickness")?stock.path("thickness").path("unit").asText():null);
            boolean sheetProfile=sheet.isObject()&&"PROFILE".equals(sheet.path("source").asText());
            boolean sheetCustom=sheet.isObject()&&"CUSTOM".equals(sheet.path("source").asText());
            s.setString(i++,sheet.isObject()?sheet.path("source").asText():null);
            s.setString(i++,sheetProfile?sheet.path("profile").path("code").asText():null);
            nullableInt(s,i++,sheetProfile?sheet.path("profile").path("version").intValue():null);
            nullableDecimal(s,i++,sheetCustom?sheet.path("width"):null);nullableDecimal(s,i++,sheetCustom?sheet.path("height"):null);
            s.setString(i++,sheetCustom&&sheet.has("unit")?sheet.path("unit").asText():null);
            s.setString(i++,sheet.isObject()&&sheet.has("orientation")?sheet.path("orientation").asText():null);
            JsonNode margins=sheet.path("margins");
            for(String edge:new String[]{"top","right","bottom","left"}) nullableDecimal(s,i++,margins.has(edge)?margins.path(edge):null);
            s.setString(i++,margins.has("unit")?margins.path("unit").asText():null);
            nullableInt(s,i++,in.copies);
            s.setArray(i,c.createArrayOf("varchar",in.stockExplicitNull?new String[]{"/stock"}:new String[0]));
            s.executeUpdate();
        }
    }
    private void nullableDecimal(java.sql.PreparedStatement s,int i,JsonNode value)throws SQLException{if(value==null||value.isMissingNode()||value.isNull())s.setNull(i,java.sql.Types.NUMERIC);else s.setBigDecimal(i,new BigDecimal(value.asText()));}
    private void nullableInt(java.sql.PreparedStatement s,int i,Integer value)throws SQLException{if(value==null)s.setNull(i,java.sql.Types.INTEGER);else s.setInt(i,value);}
    private SavedRevision readSavedRevision(Connection c, UUID owner, UUID project, UUID revision, long version, boolean replay, Instant expiry) throws SQLException {
        String sql="SELECT r.configuration_hash,r.canonical_snapshot,r.profile_snapshots::text,r.created_at,r.studio_schema_version,r.derivation_version,pc.model_family,pc.dimensions::text,pc.stock_source,pc.stock_profile_code,pc.stock_profile_version,pc.stock_category,pc.stock_name,pc.stock_gsm::text,pc.stock_thickness::text,pc.stock_thickness_unit,pc.sheet_source,pc.sheet_profile_code,pc.sheet_profile_version,pc.sheet_width::text,pc.sheet_height::text,pc.sheet_unit,pc.sheet_orientation,pc.margin_top::text,pc.margin_right::text,pc.margin_bottom::text,pc.margin_left::text,pc.margin_unit,pc.copy_count,pc.null_fields,p.name,p.created_at,p.updated_at,p.metadata_version,p.current_version,head.id FROM project_revision r JOIN paper_configuration pc ON pc.revision_id=r.id JOIN project p ON p.id=r.project_id AND p.owner_user_id=r.owner_user_id JOIN project_revision head ON head.project_id=p.id AND head.owner_user_id=p.owner_user_id AND head.version=p.current_version WHERE r.id=? AND r.project_id=? AND r.owner_user_id=? AND r.version=?";
        try(var s=c.prepareStatement(sql)){s.setObject(1,revision);s.setObject(2,project);s.setObject(3,owner);s.setLong(4,version);try(var r=s.executeQuery()){
            if(!r.next())throw new RecoveryIntegrityException();byte[] bytes=r.getBytes(2);JsonNode snapshots=mapper.readTree(r.getString(3));JsonNode envelope=mapper.readTree(bytes);
            JsonNode cfg=envelope.path("configuration").deepCopy();((ObjectNode)cfg).put("studio","PAPER");
            JsonNode relational=readSubtypeConfiguration(r,0);PaperCanonicalizer.Result verified=PaperCanonicalizer.canonicalizeWireDraft(cfg,DERIVATION_VERSION,snapshots,envelope.path("template"));
            JsonNode resolved;try{resolved=resolveProfiles(c,new SaveInput(null,version,cfg,cfg.path("modelFamily").asText(),cfg.path("stock"),cfg.path("sheet"),cfg.has("copies")?cfg.path("copies").asInt():null,cfg.has("stock")&&cfg.path("stock").isNull()));}catch(RuntimeException corrupt){throw new PersistenceIntegrityException(corrupt);}
            if(!cfg.equals(relational)||!snapshots.equals(resolved)||!MessageDigest.isEqual(bytes,verified.canonicalJson().getBytes(StandardCharsets.UTF_8))||!MessageDigest.isEqual(r.getBytes(1),verified.sha256())||r.getInt(5)!=1||!DERIVATION_VERSION.equals(r.getString(6)))throw new PersistenceIntegrityException();
            ProjectProjection projectProjection = new ProjectProjection(project, "PAPER", r.getString(31),
                    r.getTimestamp(32).toInstant(), r.getTimestamp(33).toInstant(), r.getLong(34),
                    r.getLong(35), r.getObject(36, UUID.class));
            return new SavedRevision(project,revision,version,r.getTimestamp(4).toInstant(),r.getInt(5),r.getString(6),cfg,snapshots,verified.canonicalJson(),verified.fingerprint(),replay,expiry,PaperPrintableArea.assess(cfg,snapshots),projectProjection);
        }}
        catch(Exception e){if(e instanceof SQLException x)throw x;if(e instanceof RuntimeException x)throw x;throw new PersistenceIntegrityException(e);}
    }
    private JsonNode readSubtypeConfiguration(ResultSet r,int offset)throws Exception{
        ObjectNode cfg=mapper.createObjectNode();cfg.put("studio","PAPER");String family=r.getString(7+offset);if(family!=null)cfg.put("modelFamily",family);JsonNode dimensions=mapper.readTree(r.getString(8+offset));if(!dimensions.isEmpty())cfg.set("dimensions",dimensions);
        String stockSource=r.getString(9+offset);String[] nullFields=(String[])r.getArray(30+offset).getArray();
        if("/stock".equals(nullFields.length==0?null:nullFields[0]))cfg.putNull("stock");
        else if(stockSource!=null){ObjectNode stock=cfg.putObject("stock");stock.put("source",stockSource);
            if("PROFILE".equals(stockSource)){ObjectNode p=stock.putObject("profile");p.put("code",r.getString(10+offset));p.put("version",r.getInt(11+offset));}
            else {stock.put("category",r.getString(12+offset));if(r.getString(13+offset)!=null)stock.put("name",r.getString(13+offset));stock.put("gsm",canonicalDbDecimal(r.getString(14+offset)));if(r.getString(15+offset)!=null){ObjectNode t=stock.putObject("thickness");t.put("value",canonicalDbDecimal(r.getString(15+offset)));t.put("unit",r.getString(16+offset));}}
        }
        String sheetSource=r.getString(17+offset);if(sheetSource!=null){ObjectNode sheet=cfg.putObject("sheet");sheet.put("source",sheetSource);
            if("PROFILE".equals(sheetSource)){ObjectNode p=sheet.putObject("profile");p.put("code",r.getString(18+offset));p.put("version",r.getInt(19+offset));}
            else {if(r.getString(20+offset)!=null)sheet.put("width",canonicalDbDecimal(r.getString(20+offset)));if(r.getString(21+offset)!=null)sheet.put("height",canonicalDbDecimal(r.getString(21+offset)));if(r.getString(22+offset)!=null)sheet.put("unit",r.getString(22+offset));}
            if(r.getString(23+offset)!=null)sheet.put("orientation",r.getString(23+offset));if(r.getString(28+offset)!=null){ObjectNode m=sheet.putObject("margins");m.put("unit",r.getString(28+offset));String[] edges={"top","right","bottom","left"};for(int j=0;j<4;j++)if(r.getString(24+j+offset)!=null)m.put(edges[j],canonicalDbDecimal(r.getString(24+j+offset)));}
        }
        int copies=r.getInt(29+offset);if(!r.wasNull())cfg.put("copies",copies);return cfg;
    }
    private String canonicalDbDecimal(String raw){return raw==null?null:new BigDecimal(raw).stripTrailingZeros().toPlainString();}
    private record SaveHead(long version, UUID revisionId, String fingerprint){}
    private record SavePreflight(MutationRecoveryStore.Intent intent,SavedRevision replay){}
    private record CanvasInput(UUID requestId, long expectedVersion, JsonNode configuration) { }
    private record CopyInput(UUID operationId, String name, SaveInput saveInput){}
    private record CopyPreflight(MutationRecoveryStore.Intent intent, ExistingReceipt receipt){}
    private record SavedReceipt(byte[] hash,UUID revisionId,long version,Instant expiresAt){}
    record SaveInput(UUID requestId,long expectedVersion,JsonNode configuration,String family,JsonNode stock,JsonNode sheet,Integer copies,boolean stockExplicitNull){}
      public record SavedRevision(UUID projectId,UUID revisionId,long version,Instant createdAt,int studioSchemaVersion,String derivationVersion,JsonNode configuration,JsonNode profileSnapshots,String canonicalSnapshot,String fingerprint,boolean replayed,Instant receiptExpiresAt,PaperPrintableArea.Assessment layoutAssessment,ProjectProjection project){}
    public record CanvasRevision(UUID projectId, UUID revisionId, long version, Instant createdAt,
                                 JsonNode configuration, String canonicalSnapshot, String fingerprint,
                                 boolean replayed, Instant receiptExpiresAt, ProjectProjection project) { }
    public record ProjectProjection(UUID projectId, String studio, String name, Instant createdAt,
                                    Instant updatedAt, long metadataVersion, long currentVersion,
                                    UUID currentRevisionId) { }
    public record PaperFinding(String code,String severity,String message,String field){}
    public record SaveRecoveryResult(UUID intentId,RecoveryState state,int attemptCount,UUID resultRevisionId,Long resultVersion,SavedRevision revision){}
    public static final class ProjectNotFoundException extends RuntimeException{}
    public static final class ExpectedVersionConflictException extends RuntimeException{
        private final long expectedVersion;
        private final long currentVersion;
        private final UUID currentRevisionId;
        private final String currentFingerprint;
        public ExpectedVersionConflictException(long expectedVersion, SaveHead current){
            super("expected version does not match current head");
            this.expectedVersion=expectedVersion;this.currentVersion=current.version;
            this.currentRevisionId=current.revisionId;this.currentFingerprint=current.fingerprint;
        }
        public long expectedVersion(){return expectedVersion;}
        public long currentVersion(){return currentVersion;}
        public UUID currentRevisionId(){return currentRevisionId;}
        public String currentFingerprint(){return currentFingerprint;}
    }
    public static final class IdempotencyKeyReusedException extends RuntimeException{}
    public static final class IdempotencyReceiptExpiredException extends RuntimeException{}

    private Optional<CreatedProject> readOwnedProject(Connection connection, UUID ownerId, UUID projectId)
            throws SQLException {
        try (var statement = connection.prepareStatement("""
                SELECT p.id, p.studio_type, p.name, p.created_at, p.updated_at, p.metadata_version,
                       p.current_version, r.id, r.created_at, r.studio_schema_version,
                       r.derivation_version, r.canonical_profile, r.canonical_snapshot,
                       r.configuration_hash, r.profile_snapshots::text, pc.dimensions::text,
                       pc.null_fields,
                       num_nonnulls(r.template_code,r.template_version,pc.model_family,pc.stock_source,
                         pc.stock_profile_code,pc.stock_profile_version,pc.stock_category,pc.stock_name,
                         pc.stock_gsm,pc.stock_thickness,pc.stock_thickness_unit,pc.sheet_source,
                         pc.sheet_profile_code,pc.sheet_profile_version,pc.sheet_width,pc.sheet_height,
                         pc.sheet_unit,pc.sheet_orientation,pc.margin_top,pc.margin_right,pc.margin_bottom,
                         pc.margin_left,pc.margin_unit,pc.copy_count,pc.layout_adjustments)
                  FROM project p
                  JOIN project_revision r ON r.project_id=p.id AND r.version=p.current_version
                  JOIN paper_configuration pc ON pc.revision_id=r.id
                 WHERE p.owner_user_id=? AND p.id=? AND p.studio_type='PAPER'
                """)) {
            statement.setObject(1, ownerId);
            statement.setObject(2, projectId);
            CreatedProject project;
            try (ResultSet row = statement.executeQuery()) {
                if(!row.next())return Optional.empty();project=decodeAndVerify(row);
            }
            assertSubtypeMatches(connection,project.revisionId(),project.configuration());return Optional.of(project);
        }
    }

    private CreatedProject lockCopySource(Connection connection, UUID ownerId, UUID sourceProjectId)
            throws SQLException {
        try (var statement = connection.prepareStatement("""
                SELECT current_version FROM project
                 WHERE owner_user_id=? AND id=? AND studio_type='PAPER' FOR UPDATE
                """)) {
            statement.setObject(1, ownerId); statement.setObject(2, sourceProjectId);
            try (var row = statement.executeQuery()) {
                if (!row.next()) throw new ProjectNotFoundException();
            }
        }
        return readOwnedProject(connection, ownerId, sourceProjectId).orElseThrow(ProjectNotFoundException::new);
    }

    private void assertSubtypeMatches(Connection c,UUID revision,JsonNode configuration)throws SQLException{
        String sql="SELECT model_family,dimensions::text,stock_source,stock_profile_code,stock_profile_version,stock_category,stock_name,stock_gsm::text,stock_thickness::text,stock_thickness_unit,sheet_source,sheet_profile_code,sheet_profile_version,sheet_width::text,sheet_height::text,sheet_unit,sheet_orientation,margin_top::text,margin_right::text,margin_bottom::text,margin_left::text,margin_unit,copy_count,null_fields FROM paper_configuration WHERE revision_id=?";
        try(var s=c.prepareStatement(sql)){s.setObject(1,revision);try(var r=s.executeQuery()){if(!r.next())throw new PersistenceIntegrityException();try{if(!configuration.equals(readSubtypeConfiguration(r,-6)))throw new PersistenceIntegrityException();}catch(PersistenceIntegrityException e){throw e;}catch(Exception e){throw new PersistenceIntegrityException(e);}}}
    }

    private CreatedProject decodeAndVerify(ResultSet row) throws SQLException {
        try {
            byte[] storedBytes = row.getBytes(13);
            byte[] storedHash = row.getBytes(14);
            JsonNode snapshots = mapper.readTree(row.getString(15));
            JsonNode dimensions = mapper.readTree(row.getString(16));
            String[] nullFields = (String[]) row.getArray(17).getArray();
            if (!"PAPER".equals(row.getString(2)) || row.getInt(10) != 1
                    || !DERIVATION_VERSION.equals(row.getString(11))
                    || !CANONICAL_PROFILE.equals(row.getString(12))
                    || !dimensions.isObject() || !snapshots.isArray()) {
                throw new PersistenceIntegrityException();
            }
            JsonNode envelope = mapper.readTree(storedBytes);
            JsonNode configuration = envelope.path("configuration").deepCopy();
            if (!configuration.isObject()) throw new PersistenceIntegrityException();
            ((ObjectNode) configuration).put("studio", "PAPER");
            PaperCanonicalizer.Result expected = PaperCanonicalizer.canonicalizeWireDraft(
                    configuration, DERIVATION_VERSION, snapshots, envelope.path("template"));
            if (!MessageDigest.isEqual(storedBytes, expected.canonicalJson().getBytes(StandardCharsets.UTF_8))
                    || !MessageDigest.isEqual(storedHash, expected.sha256())) {
                throw new PersistenceIntegrityException();
            }
            return new CreatedProject(row.getObject(1, UUID.class), row.getObject(8, UUID.class),
                    row.getString(2), row.getString(3), row.getTimestamp(4).toInstant(),
                    row.getTimestamp(5).toInstant(), row.getLong(6), row.getLong(7),
                    row.getTimestamp(9).toInstant(), row.getInt(10), row.getString(11),
                    row.getString(12), configuration, snapshots, expected.canonicalJson(), expected.fingerprint(),PaperPrintableArea.assess(configuration,snapshots), false);
        } catch (PersistenceIntegrityException e) {
            throw e;
        } catch (Exception e) {
            throw new PersistenceIntegrityException(e);
        }
    }

    private static CreatedProject withReplay(CreatedProject project) {
        return new CreatedProject(project.projectId(), project.revisionId(), project.studio(), project.name(),
                project.createdAt(), project.updatedAt(), project.metadataVersion(), project.currentVersion(),
                project.revisionCreatedAt(), project.studioSchemaVersion(), project.derivationVersion(),
                project.canonicalProfile(), project.configuration(), project.profileSnapshots(),
                project.canonicalSnapshot(), project.fingerprint(), project.layoutAssessment(), true);
    }

    private ExistingReceipt findReceipt(Connection connection, UUID ownerId, UUID operationId) throws SQLException {
        return findReceipt(connection, ownerId, operationId, "CREATE");
    }

    private ExistingReceipt findReceipt(Connection connection, UUID ownerId, UUID operationId, String operationKind)
            throws SQLException {
        try (var statement = connection.prepareStatement("""
                SELECT request_hash, result_project_id, result_deleted_at, expires_at
                  FROM project_operation_receipt
                 WHERE owner_user_id=? AND operation_kind=? AND operation_id=?
                """)) {
            statement.setObject(1, ownerId);
            statement.setString(2, operationKind);
            statement.setObject(3, operationId);
            try (ResultSet row = statement.executeQuery()) {
                if (!row.next()) return null;
                var deletedAt = row.getTimestamp(3);
                var expiresAt = row.getTimestamp(4);
                return new ExistingReceipt(row.getBytes(1), row.getObject(2, UUID.class),
                        deletedAt == null ? null : deletedAt.toInstant(),
                        expiresAt == null ? null : expiresAt.toInstant());
            }
        }
    }

    private void insertProject(Connection c, UUID id, UUID owner, String name, Instant at) throws SQLException {
        try (var s = c.prepareStatement("""
                INSERT INTO project(id,owner_user_id,studio_type,name,created_at,updated_at,current_version,metadata_version)
                VALUES (?,?,'PAPER',?,?,?,1,1)
                """)) {
            s.setObject(1, id); s.setObject(2, owner); s.setString(3, name);
            s.setTimestamp(4, java.sql.Timestamp.from(at)); s.setTimestamp(5, java.sql.Timestamp.from(at));
            s.executeUpdate();
        }
    }

    private void insertRevision(Connection c, UUID id, UUID projectId, UUID owner,
                                PaperCanonicalizer.Result canonical, Instant at) throws SQLException {
        try (var s = c.prepareStatement("""
                INSERT INTO project_revision(id,project_id,owner_user_id,version,studio_type,
                    studio_schema_version,derivation_version,template_code,template_version,created_at,
                    configuration_hash,canonical_profile,canonical_snapshot,profile_snapshots)
                VALUES (?,?,?,1,'PAPER',1,?,NULL,NULL,?,?,?,?,?::jsonb)
                """)) {
            s.setObject(1, id); s.setObject(2, projectId); s.setObject(3, owner);
            s.setString(4, DERIVATION_VERSION); s.setTimestamp(5, java.sql.Timestamp.from(at));
            s.setBytes(6, canonical.sha256()); s.setString(7, CANONICAL_PROFILE);
            s.setBytes(8, canonical.canonicalJson().getBytes(StandardCharsets.UTF_8)); s.setString(9, "[]");
            s.executeUpdate();
        }
    }

    private void insertEmptyPaperSubtype(Connection c, UUID revisionId) throws SQLException {
        try (var s = c.prepareStatement("""
                INSERT INTO paper_configuration(revision_id,studio_type,dimensions,null_fields)
                VALUES (?,'PAPER','{}'::jsonb,'{}'::varchar[])
                """)) {
            s.setObject(1, revisionId);
            s.executeUpdate();
        }
    }

    private void insertReceipt(Connection c, UUID receiptId, UUID owner, UUID operationId,
                               byte[] requestHash, UUID projectId, Instant at) throws SQLException {
        try (var s = c.prepareStatement("""
                INSERT INTO project_operation_receipt(id,owner_user_id,operation_kind,operation_id,
                    request_hash,result_project_id,created_at)
                VALUES (?,?,'CREATE',?,?,?,?)
                """)) {
            s.setObject(1, receiptId); s.setObject(2, owner); s.setObject(3, operationId);
            s.setBytes(4, requestHash); s.setObject(5, projectId); s.setTimestamp(6, java.sql.Timestamp.from(at));
            s.executeUpdate();
        }
    }

    private void insertCopyReceipt(Connection c, UUID receiptId, UUID owner, UUID operationId,
                                   byte[] requestHash, UUID projectId, Instant at) throws SQLException {
        try (var s = c.prepareStatement("""
                INSERT INTO project_operation_receipt(id,owner_user_id,operation_kind,operation_id,
                    request_hash,result_project_id,created_at)
                VALUES (?,?,'COPY',?,?,?,?)
                """)) {
            s.setObject(1, receiptId); s.setObject(2, owner); s.setObject(3, operationId);
            s.setBytes(4, requestHash); s.setObject(5, projectId); s.setTimestamp(6, java.sql.Timestamp.from(at));
            s.executeUpdate();
        }
    }

    private byte[] createRequestHash(String name, String studio, String mutationNotAfter) {
        ObjectNode body = mapper.createObjectNode();
        body.put("name", name);
        body.put("studio", studio);
        ObjectNode envelope = mapper.createObjectNode();
        envelope.set("body", body);
        envelope.put("notAfter", mutationNotAfter);
        envelope.put("operation", "CREATE");
        envelope.putNull("target");
        envelope.put("version", 1);
        try {
            return MessageDigest.getInstance("SHA-256").digest(
                    PaperCanonicalizer.canonicalizeRequestBody(envelope).getBytes(StandardCharsets.UTF_8));
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 is required", e);
        }
    }

    private CopyInput validateCopy(JsonNode request) {
        if (!request.isObject() || !request.path("operationId").isTextual()
                || !request.path("name").isTextual() || !request.path("studioSchemaVersion").isIntegralNumber()
                || request.path("studioSchemaVersion").asInt() != 1
                || !DERIVATION_VERSION.equals(request.path("derivationVersion").asText())
                || !request.has("configuration") || !request.has("template") || !request.path("template").isNull())
            throw new IllegalArgumentException("invalid COPY envelope or unavailable template");
        requireKeys(request, Set.of("operationId", "name", "studioSchemaVersion", "derivationVersion",
                "configuration", "template"));
        UUID operationId;
        try {
            operationId = UUID.fromString(request.path("operationId").asText());
            if (!operationId.toString().equals(request.path("operationId").asText()))
                throw new IllegalArgumentException("operationId must be canonical lowercase UUID text");
        } catch (RuntimeException invalid) {
            throw new IllegalArgumentException("invalid COPY operationId", invalid);
        }
        ObjectNode saveRequest = mapper.createObjectNode();
        saveRequest.put("requestId", operationId.toString());
        saveRequest.put("expectedVersion", 1);
        saveRequest.put("studioSchemaVersion", 1);
        saveRequest.put("derivationVersion", DERIVATION_VERSION);
        saveRequest.set("configuration", request.path("configuration").deepCopy());
        saveRequest.putNull("template");
        return new CopyInput(operationId, request.path("name").asText(), validateSave(saveRequest));
    }

    private byte[] copyRequestHash(JsonNode request, String deadline, String route) {
        ObjectNode envelope = mapper.createObjectNode(); envelope.set("body", request.deepCopy());
        envelope.put("notAfter", deadline); envelope.put("operation", "COPY");
        envelope.put("route", route); envelope.put("version", 1);
        try {
            return MessageDigest.getInstance("SHA-256").digest(
                    PaperCanonicalizer.canonicalizeRequestBody(envelope).getBytes(StandardCharsets.UTF_8));
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 is required", e);
        }
    }

    private Instant parseDeadline(String value) {
        if (value == null || !value.matches("\\d{4}-\\d{2}-\\d{2}T\\d{2}:\\d{2}:\\d{2}\\.\\d{6}Z")) {
            throw new InvalidMutationDeadlineException();
        }
        try {
            return Instant.from(MUTATION_DEADLINE_FORMAT.parse(value));
        } catch (RuntimeException invalid) {
            throw new InvalidMutationDeadlineException();
        }
    }

    private PaperCanonicalizer.Result emptyPaperCanonical() {
        try {
            return PaperCanonicalizer.canonicalizeWireDraft(mapper.readTree("{\"studio\":\"PAPER\"}"),
                    DERIVATION_VERSION, mapper.readTree("[]"), null);
        } catch (Exception e) {
            throw new IllegalStateException(e);
        }
    }

    private record ExistingReceipt(byte[] requestHash, UUID projectId, Instant deletedAt, Instant expiresAt) { }

    public enum RecoveryState { PREPARED, IN_PROGRESS, OUTCOME_UNKNOWN, COMMITTED, CLOSED_NOT_COMMITTED }

    public record RecoveryResult(UUID intentId, String kind, UUID operationId, Instant notAfter,
                                 Instant createdAt, Instant stateChangedAt, int attemptCount,
                                 RecoveryState state, UUID resultProjectId, UUID resultRevisionId,
                                 Long resultVersion, CreatedProject project) { }

    public record CreatedProject(UUID projectId, UUID revisionId, String studio, String name,
                                 Instant createdAt, Instant updatedAt, long metadataVersion,
                                 long currentVersion, Instant revisionCreatedAt, int studioSchemaVersion,
                                 String derivationVersion, String canonicalProfile, JsonNode configuration, JsonNode profileSnapshots,
                                 String canonicalSnapshot, String fingerprint,PaperPrintableArea.Assessment layoutAssessment,
                                 boolean replayed) { }

    public static final class OperationIdReusedException extends RuntimeException { }
    public static final class MutationIntentClosedException extends RuntimeException { }
    public static final class RecoveryIntegrityException extends RuntimeException {
        public RecoveryIntegrityException() { super("mutation recovery evidence is inconsistent"); }
        public RecoveryIntegrityException(Throwable cause) { super("mutation recovery evidence is inconsistent", cause); }
    }
    public static final class MutationWindowClosedException extends RuntimeException { }
    public static final class InvalidMutationDeadlineException extends RuntimeException { }
    public static final class ProjectRetiredException extends RuntimeException {
        private final Instant expiresAt;
        public ProjectRetiredException(Instant expiresAt) { this.expiresAt = expiresAt; }
        public Instant expiresAt() { return expiresAt; }
    }
    public static final class PersistenceIntegrityException extends RuntimeException {
        public PersistenceIntegrityException() { super("persisted Paper project failed exact readback"); }
        public PersistenceIntegrityException(Throwable cause) { super("persisted Paper project failed exact readback", cause); }
    }
    public static final class PersistenceUnavailableException extends RuntimeException {
        public PersistenceUnavailableException(Throwable cause) { super("Paper project persistence unavailable", cause); }
    }
}
