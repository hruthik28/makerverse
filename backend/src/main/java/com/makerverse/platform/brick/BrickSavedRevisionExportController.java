package com.makerverse.platform.brick;

import com.makerverse.identity.OwnerPrincipal;
import com.makerverse.platform.book.BookSavedRevisionExportController;
import com.makerverse.platform.shared.ProjectCollaborationStore;
import com.makerverse.identity.PersistentRateLimiter;
import com.makerverse.platform.security.ClientAddressResolver;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.autoconfigure.condition.ConditionalOnExpression;
import org.springframework.context.annotation.Profile;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RestController;
import tools.jackson.core.JsonParser;
import tools.jackson.core.StreamReadFeature;
import tools.jackson.core.json.JsonFactory;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.util.Set;
import java.util.UUID;
import java.util.Optional;

/** Owner-scoped Brick current-head export. It is absent unless the disposable profile and both server flags are active. */
@RestController
@Profile({"makerverse-disposable-e2e", "persistent-acceptance", "production-studios"})
@ConditionalOnExpression("(${makerverse.brick.persistence.enabled:false} and ${makerverse.brick.export.enabled:false}) or (${makerverse.book.persistence.enabled:false} and ${makerverse.book.export.enabled:false})")
public final class BrickSavedRevisionExportController {
    private static final int MAX_REQUEST_BYTES = 1_024;
    private static final Set<String> REQUEST_FIELDS = Set.of("revisionId", "format");
    private static final ObjectMapper STRICT_JSON = new ObjectMapper(JsonFactory.builder()
            .enable(StreamReadFeature.STRICT_DUPLICATE_DETECTION).build());

    private final Optional<BrickProjectPersistence> persistence;
    private final Optional<BrickRevisionExportService> exports;
    private final Optional<BookSavedRevisionExportController> book;
    private final PersistentRateLimiter limits;
    private final ClientAddressResolver addresses;
    private final ProjectCollaborationStore collaboration;

    public BrickSavedRevisionExportController(Optional<BrickProjectPersistence> persistence, Optional<BrickRevisionExportService> exports,
                                               Optional<BookSavedRevisionExportController> book,
                                               PersistentRateLimiter limits, ClientAddressResolver addresses,
                                               ProjectCollaborationStore collaboration) {
        this.persistence = persistence;
        this.exports = exports;
        this.book = book;
        this.limits = limits;
        this.addresses = addresses;
        this.collaboration = collaboration;
    }

    @PostMapping(value = "/api/v1/projects/{projectId}/exports", consumes = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<byte[]> export(@PathVariable UUID projectId, HttpServletRequest request) {
        OwnerPrincipal owner = owner();
        UUID projectOwner = collaboration.studioOwner(owner.userId(), projectId);
        return exportOwned(projectOwner, owner.userId(), projectId, request);
    }

    private ResponseEntity<byte[]> exportOwned(UUID projectOwner, UUID actor, UUID projectId, HttpServletRequest request) {
        boolean bookProject = book.isPresent() && book.get().owns(projectOwner, projectId);
        limits.admit(bookProject ? "studio:book:export" : "studio:brick:export",
                addresses.resolve(request), actor.toString());
        if (!request.getParameterMap().isEmpty()) throw new BrickExportRequestInvalidException(400);
        MediaType contentType;
        try { contentType = MediaType.parseMediaType(request.getContentType()); }
        catch (RuntimeException malformed) { throw new BrickExportRequestInvalidException(400); }
        if (!MediaType.APPLICATION_JSON.equalsTypeAndSubtype(contentType)) throw new BrickExportRequestInvalidException(400);

        ParsedRequest input = parseRequest(request);
        if (bookProject) {
            return book.get().export(projectOwner, projectId,
                    new BookSavedRevisionExportController.Request(input.revisionId(), input.format()), request);
        }
        if (persistence.isEmpty() || exports.isEmpty()) throw new BrickExportNotFoundException();
        BrickProjectPersistence.SavedBrickRevision saved;
        try {
            saved = persistence.get().readCurrentForExport(projectOwner, projectId, input.revisionId());
        } catch (BrickProjectNotFoundException absentOrForeign) {
            throw new BrickExportNotFoundException();
        }
        BrickRevisionExportService.Format format = switch (input.format()) {
            case "CSV" -> BrickRevisionExportService.Format.CSV;
            case "PDF" -> BrickRevisionExportService.Format.PDF;
            default -> throw new BrickExportFormatUnsupportedException();
        };
        BrickRevisionExportService.Artifact artifact = exports.get().generate(saved, format);
        String filename = "makerverse-brick-" + projectId + "-r" + saved.version() + "." + artifact.extension();
        return ResponseEntity.ok().cacheControl(CacheControl.noStore())
                .contentType(MediaType.parseMediaType(artifact.mediaType()))
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"" + filename + "\"")
                .header("X-Content-Type-Options", "nosniff")
                .body(artifact.bytes());
    }

    private static ParsedRequest parseRequest(HttpServletRequest request) {
        byte[] bytes = readBounded(request);
        try (JsonParser parser = STRICT_JSON.createParser(bytes)) {
            JsonNode root = STRICT_JSON.readTree(parser);
            if (root == null || !root.isObject() || root.size() != REQUEST_FIELDS.size())
                throw new BrickExportRequestInvalidException(400);
            var names = root.propertyNames();
            if (!REQUEST_FIELDS.equals(names)) throw new BrickExportRequestInvalidException(400);
            JsonNode revision = root.get("revisionId"), format = root.get("format");
            if (revision == null || !revision.isString() || format == null || !format.isString())
                throw new BrickExportRequestInvalidException(400);
            String token = revision.stringValue();
            if (token.length() != 36 || !token.matches("[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}"))
                throw new BrickExportRequestInvalidException(400);
            UUID revisionId = UUID.fromString(token);
            String parsedFormat = format.stringValue();
            if (parser.nextToken() != null) throw new BrickExportRequestInvalidException(400);
            return new ParsedRequest(revisionId, parsedFormat);
        } catch (tools.jackson.core.JacksonException | IllegalArgumentException malformed) {
            throw new BrickExportRequestInvalidException(400);
        }
    }

    private static byte[] readBounded(HttpServletRequest request) {
        if (request.getContentLengthLong() > MAX_REQUEST_BYTES) throw new BrickExportRequestInvalidException(413);
        try (var input = request.getInputStream(); var output = new ByteArrayOutputStream()) {
            byte[] buffer = new byte[256];
            int read;
            while ((read = input.read(buffer)) != -1) {
                if (output.size() + read > MAX_REQUEST_BYTES) throw new BrickExportRequestInvalidException(413);
                output.write(buffer, 0, read);
            }
            return output.toByteArray();
        } catch (IOException failure) {
            throw new BrickExportRequestInvalidException(400);
        }
    }

    private static OwnerPrincipal owner() {
        var authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication == null || !(authentication.getPrincipal() instanceof OwnerPrincipal principal))
            throw new IllegalStateException("authenticated owner required");
        return principal;
    }

    private record ParsedRequest(UUID revisionId, String format) { }

    public static final class BrickExportRequestInvalidException extends RuntimeException {
        private final int status;
        BrickExportRequestInvalidException(int status) { this.status = status; }
        public int status() { return status; }
    }
    public static final class BrickExportNotFoundException extends RuntimeException { }
}
