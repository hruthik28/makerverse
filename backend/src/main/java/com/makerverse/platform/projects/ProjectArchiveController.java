package com.makerverse.platform.projects;

import com.makerverse.identity.OwnerPrincipal;
import com.makerverse.identity.PersistentRateLimiter;
import com.makerverse.platform.persistence.DatabaseClockWatermark;
import com.makerverse.platform.security.ClientAddressResolver;
import com.makerverse.platform.projects.PaperProjectIntegrationConfiguration.PaperMutationAuthority;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Profile;
import org.springframework.http.CacheControl;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.bind.annotation.*;

import javax.sql.DataSource;
import java.time.Duration;
import java.time.Instant;
import java.util.Map;
import java.util.UUID;

/** Logical deletion retains revisions and all operation receipts. Archived projects are read only. */
@RestController
@Profile({"makerverse-disposable-e2e", "persistent-acceptance", "production-studios"})
@ConditionalOnProperty(name = "makerverse.paper.integration.enabled", havingValue = "true")
public final class ProjectArchiveController {
    public record Archive(UUID operationId, Long expectedMetadataVersion, Boolean confirmed) { }
    public record Receipt(UUID operationId, UUID projectId, long metadataVersion, long currentVersion, Instant archivedAt) { }
    private final DatabaseClockWatermark clock;
    private final PaperMutationAuthority authority;
    private final PersistentRateLimiter limits;
    private final ClientAddressResolver addresses;

    public ProjectArchiveController(DataSource source, PaperMutationAuthority authority,
            PersistentRateLimiter limits, ClientAddressResolver addresses) {
        this.clock = new DatabaseClockWatermark(source, Duration.ofSeconds(10));
        this.authority = authority; this.limits = limits; this.addresses = addresses;
    }

    @PostMapping("/api/v1/studio-workflow/projects/{projectId}/archive")
    public ResponseEntity<?> archive(@PathVariable UUID projectId, @RequestBody Archive request,
            @RequestHeader(value = "Mutation-Not-After", required = false) String deadline, HttpServletRequest http) {
        var auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth == null || !(auth.getPrincipal() instanceof OwnerPrincipal owner))
            throw new IllegalStateException("authenticated owner required");
        UUID user = owner.userId();
        limits.admit("studio:archive", addresses.resolve(http), user.toString());
        Instant notAfter;
        try {
            if (request == null || request.operationId() == null || request.expectedMetadataVersion() == null
                    || request.expectedMetadataVersion() < 1 || !Boolean.TRUE.equals(request.confirmed())
                    || deadline == null || !deadline.matches("\\d{4}-\\d{2}-\\d{2}T\\d{2}:\\d{2}:\\d{2}\\.\\d{6}Z"))
                throw new IllegalArgumentException();
            notAfter = Instant.parse(deadline);
        } catch (RuntimeException invalid) {
            return ResponseEntity.badRequest().body(Map.of("code", "CONFIRMED_ARCHIVE_REQUIRED"));
        }
        try {
            Receipt result = clock.inFencedTransaction(authority.lineageId(), authority.authorityEpoch(), (connection, boundary) -> {
                long metadata, current;
                try (var project = connection.prepareStatement(
                        "SELECT metadata_version,current_version FROM project WHERE id=? AND owner_user_id=? FOR UPDATE")) {
                    project.setObject(1, projectId); project.setObject(2, user);
                    try (var row = project.executeQuery()) {
                        if (!row.next()) throw new Missing();
                        metadata = row.getLong(1); current = row.getLong(2);
                    }
                }
                try (var previous = connection.prepareStatement("""
                        SELECT project_id,metadata_version,current_version,archived_at FROM project_archive_receipt
                         WHERE owner_user_id=? AND operation_id=?
                        """)) {
                    previous.setObject(1, user); previous.setObject(2, request.operationId());
                    try (var row = previous.executeQuery()) {
                        if (row.next()) {
                            if (!projectId.equals(row.getObject(1, UUID.class)) || request.expectedMetadataVersion() != row.getLong(2))
                                throw new Conflict();
                            return new Receipt(request.operationId(), projectId, row.getLong(2), row.getLong(3), row.getTimestamp(4).toInstant());
                        }
                    }
                }
                if (metadata != request.expectedMetadataVersion() || !notAfter.isAfter(boundary)
                        || notAfter.isAfter(boundary.plusSeconds(300))) throw new Conflict();
                try (var existing = connection.prepareStatement("SELECT 1 FROM project_archive_receipt WHERE project_id=?")) {
                    existing.setObject(1, projectId);
                    try (var row = existing.executeQuery()) { if (row.next()) throw new Conflict(); }
                }
                try (var insert = connection.prepareStatement("""
                        INSERT INTO project_archive_receipt(project_id,owner_user_id,operation_id,metadata_version,current_version,archived_at)
                        VALUES (?,?,?,?,?,?)
                        """)) {
                    insert.setObject(1, projectId); insert.setObject(2, user); insert.setObject(3, request.operationId());
                    insert.setLong(4, metadata); insert.setLong(5, current);
                    insert.setTimestamp(6, java.sql.Timestamp.from(boundary)); insert.executeUpdate();
                }
                return new Receipt(request.operationId(), projectId, metadata, current, boundary);
            });
            return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(result);
        } catch (Missing absent) {
            return ResponseEntity.notFound().build();
        } catch (Conflict conflict) {
            return ResponseEntity.status(409).body(Map.of("code", "ARCHIVE_CONFLICT"));
        }
    }
    private static final class Missing extends RuntimeException { }
    private static final class Conflict extends RuntimeException { }
}
