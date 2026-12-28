package com.makerverse.platform.api;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataAccessException;
import com.makerverse.identity.CsrfTokenCipher;
import com.makerverse.identity.AuthLifecycleController;
import com.makerverse.identity.AccountLifecycleController;
import com.makerverse.identity.PersistentRateLimiter;
import com.makerverse.platform.security.ClientAddressResolver;
import com.makerverse.platform.projects.CursorProjectListingController;
import com.makerverse.platform.projects.ProjectShellCreationController;
import com.makerverse.platform.projects.ProjectShellPersistence;
import com.makerverse.platform.projects.ProjectDetailController;
import com.makerverse.platform.projects.ProjectMetadataPersistence;
import com.makerverse.platform.projects.ProjectMetadataRenameController;
import com.makerverse.platform.projects.PaperProjectController;
import com.makerverse.platform.projects.PaperProjectPersistence;
import com.makerverse.platform.persistence.DatabaseClockWatermark;
import com.makerverse.book.BookValidationException;
import com.makerverse.brick.BrickInputException;
import com.makerverse.platform.brick.BrickCatalogueReleaseException;
import com.makerverse.platform.brick.BrickProjectNotFoundException;
import com.makerverse.platform.brick.BrickExportRevisionStaleException;
import com.makerverse.platform.brick.BrickExportCapacityException;
import com.makerverse.platform.brick.BrickExportTimeoutException;
import com.makerverse.platform.brick.BrickExportTooLargeException;
import com.makerverse.platform.brick.BrickExportBlockedException;
import com.makerverse.platform.brick.BrickExportFormatUnsupportedException;
import com.makerverse.platform.brick.BrickSavedRevisionExportController;
import com.makerverse.platform.brick.BrickRevisionConflictException;
import com.makerverse.platform.brick.BrickRevisionRetentionUnavailableException;
import com.makerverse.platform.brick.BrickSnapshotIntegrityException;
import com.makerverse.platform.brick.BrickRevisionHistoryController;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.web.HttpMediaTypeNotAcceptableException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.validation.FieldError;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.servlet.resource.NoResourceFoundException;
import jakarta.servlet.http.HttpServletRequest;

import java.util.List;
import java.util.Map;
import java.util.Comparator;

@RestControllerAdvice
public class ApiExceptionHandler {
    @ExceptionHandler(com.makerverse.platform.shared.ProjectCollaborationStore.Failure.class)
    public ProblemDetail collaborationFailure(com.makerverse.platform.shared.ProjectCollaborationStore.Failure failure,
                                              HttpServletRequest request) {
        boolean brickRevision = request.getRequestURI().startsWith("/api/v1/brick/saved-configurations/");
        String detail = failure.status() == 404
                ? (brickRevision ? "The requested Brick project revision was not found." : "The requested project was not found.")
                : "The requested project operation could not be completed.";
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(
                org.springframework.http.HttpStatusCode.valueOf(failure.status()), detail);
        problem.setProperty("code", failure.status() == 404
                ? (brickRevision ? "NOT_FOUND" : "PROJECT_NOT_FOUND") : "COLLABORATION_DENIED");
        problem.setProperty("traceId", traceId(request));
        return problem;
    }
    @ExceptionHandler(HttpMediaTypeNotAcceptableException.class)
    public ResponseEntity<Void> handleNotAcceptable(HttpMediaTypeNotAcceptableException exception) {
        // No response body can be negotiated for this request.
        return ResponseEntity.status(HttpStatus.NOT_ACCEPTABLE).header("Vary", "Accept").build();
    }

    @ExceptionHandler(com.makerverse.platform.book.BookSavedRevisionExportController.InvalidExport.class)
    public ProblemDetail bookExportInvalid(HttpServletRequest request) {
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(HttpStatus.BAD_REQUEST, "The Book export request is invalid.");
        problem.setProperty("code", "FORMAT_NOT_SUPPORTED");
        problem.setProperty("traceId", traceId(request));
        return problem;
    }

    @ExceptionHandler(com.makerverse.platform.book.BookSavedRevisionExportController.Busy.class)
    public ProblemDetail bookExportBusy(HttpServletRequest request) {
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(HttpStatus.TOO_MANY_REQUESTS, "Book export capacity is temporarily unavailable.");
        problem.setProperty("code", "RATE_LIMITED");
        problem.setProperty("traceId", traceId(request));
        return problem;
    }
    @ExceptionHandler(com.makerverse.platform.book.BookProjectPersistence.Conflict.class)
    public ProblemDetail bookRevisionConflict(com.makerverse.platform.book.BookProjectPersistence.Conflict exception,
                                              HttpServletRequest request) {
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(HttpStatus.CONFLICT, "The saved revision has changed.");
        problem.setTitle("Book revision conflict");
        problem.setProperty("code", "BOOK_REVISION_CONFLICT");
        problem.setProperty("currentVersion", exception.currentVersion);
        problem.setProperty("traceId", traceId(request));
        return problem;
    }

    @ExceptionHandler(com.makerverse.platform.book.BookSavedRevisionExportController.NonFit.class)
    public ProblemDetail bookExportNonFit(HttpServletRequest request) {
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(HttpStatus.UNPROCESSABLE_ENTITY,
                "The saved Book layout does not fit the sheet.");
        problem.setTitle("Export blocked");
        problem.setProperty("code", "EXPORT_BLOCKED");
        problem.setProperty("traceId", traceId(request));
        return problem;
    }
    private static final Logger log = LoggerFactory.getLogger(ApiExceptionHandler.class);

    @ExceptionHandler(CursorProjectListingController.ListingFailure.class)
    public ProblemDetail handleProjectListingFailure(CursorProjectListingController.ListingFailure exception,
                                                      HttpServletRequest request) {
        HttpStatus status = HttpStatus.valueOf(exception.status());
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(status,
                status.is4xxClientError() ? "The project list request is invalid." : "The application service is temporarily unavailable.");
        problem.setTitle(status.is4xxClientError() ? "Project list request rejected" : "Service unavailable");
        problem.setProperty("code", exception.code());
        if (exception.field() != null) problem.setProperty("fieldErrors", List.of(Map.of("field", exception.field(),
                "code", exception.code(), "message", "Enter a valid project list value.")));
        problem.setProperty("traceId", traceId(request));
        return problem;
    }

    @ExceptionHandler(ProjectShellCreationController.ShellFailure.class)
    public ProblemDetail handleProjectShellFailure(ProjectShellCreationController.ShellFailure exception,
                                                    HttpServletRequest request) {
        HttpStatus status = HttpStatus.valueOf(exception.status());
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(status, "The project shell request is invalid.");
        problem.setTitle("Project shell request rejected");
        problem.setProperty("code", exception.code());
        problem.setProperty("fieldErrors", List.of(Map.of("field", exception.field(),
                "code", exception.code(), "message", "Enter a valid value.")));
        problem.setProperty("traceId", traceId(request));
        return problem;
    }

    @ExceptionHandler(ProjectShellPersistence.OperationIdReusedException.class)
    public ProblemDetail handleProjectShellOperationReuse(HttpServletRequest request) {
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(HttpStatus.CONFLICT,
                "This operation identity was already used for a different request.");
        problem.setTitle("Operation identity conflict"); problem.setProperty("code", "OPERATION_ID_REUSED");
        problem.setProperty("traceId", traceId(request)); return problem;
    }

    @ExceptionHandler(ProjectShellPersistence.ProjectRetiredException.class)
    public ProblemDetail handleRetiredProjectShell(HttpServletRequest request) {
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(HttpStatus.CONFLICT,
                "This project operation has already been retired.");
        problem.setTitle("Project operation retired"); problem.setProperty("code", "PROJECT_OPERATION_RETIRED");
        problem.setProperty("traceId", traceId(request)); return problem;
    }

    @ExceptionHandler(ProjectShellPersistence.ProjectShellPersistenceIntegrityException.class)
    public ProblemDetail handleProjectShellIntegrity(HttpServletRequest request) {
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(HttpStatus.SERVICE_UNAVAILABLE,
                "The project service is temporarily unavailable.");
        problem.setTitle("Service unavailable"); problem.setProperty("code", "SERVICE_UNAVAILABLE");
        problem.setProperty("traceId", traceId(request)); return problem;
    }

    @ExceptionHandler(ProjectDetailController.ProjectNotFoundException.class)
    public ProblemDetail handleProjectNotFound(HttpServletRequest request) {
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(HttpStatus.NOT_FOUND,
                "The requested project was not found.");
        problem.setTitle("Not found"); problem.setProperty("code", "PROJECT_NOT_FOUND");
        problem.setProperty("traceId", traceId(request)); return problem;
    }

    @ExceptionHandler(ProjectDetailController.DetailRequestInvalidException.class)
    public ProblemDetail handleProjectDetailRequestInvalid(HttpServletRequest request) {
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(HttpStatus.BAD_REQUEST,
                "The project detail request is invalid.");
        problem.setTitle("Project detail request rejected"); problem.setProperty("code", "VALIDATION_FAILED");
        problem.setProperty("traceId", traceId(request)); return problem;
    }

    @ExceptionHandler(ProjectMetadataRenameController.RenameFailure.class)
    public ProblemDetail handleProjectRenameFailure(ProjectMetadataRenameController.RenameFailure exception,
                                                     HttpServletRequest request) {
        HttpStatus status = HttpStatus.valueOf(exception.status());
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(status, "The project rename request is invalid.");
        problem.setTitle("Project rename rejected");
        problem.setProperty("code", exception.code());
        problem.setProperty("fieldErrors", List.of(Map.of("field", exception.field(), "code", exception.code(),
                "message", "Enter a valid value.")));
        problem.setProperty("traceId", traceId(request));
        return problem;
    }

    @ExceptionHandler(PaperProjectController.PaperRequestFailure.class)
    public ProblemDetail handlePaperRequestFailure(PaperProjectController.PaperRequestFailure exception,
                                                   HttpServletRequest request) {
        ProblemDetail problem = validationProblem(request);
        problem.setProperty("fieldErrors", List.of(Map.of("field", exception.field(), "code", exception.code(),
                "message", "Enter a valid Paper request value.")));
        return problem;
    }

    @ExceptionHandler(PaperProjectPersistence.ProjectNotFoundException.class)
    public ProblemDetail handlePaperProjectNotFound(HttpServletRequest request) {
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(HttpStatus.NOT_FOUND,
                "The requested project was not found.");
        problem.setTitle("Not found"); problem.setProperty("code", "PROJECT_NOT_FOUND");
        problem.setProperty("traceId", traceId(request)); return problem;
    }

    @ExceptionHandler(PaperProjectPersistence.ExpectedVersionConflictException.class)
    public ProblemDetail handlePaperVersionConflict(PaperProjectPersistence.ExpectedVersionConflictException exception,
                                                    HttpServletRequest request) {
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(HttpStatus.CONFLICT,
                "The Paper project changed. Reload its current saved revision before saving again.");
        problem.setTitle("Version conflict"); problem.setProperty("code", "VERSION_CONFLICT");
        problem.setProperty("expectedVersion", exception.expectedVersion());
        problem.setProperty("currentVersion", exception.currentVersion());
        problem.setProperty("currentRevisionId", exception.currentRevisionId());
        problem.setProperty("currentFingerprint", exception.currentFingerprint());
        problem.setProperty("traceId", traceId(request)); return problem;
    }

    @ExceptionHandler(PaperProjectPersistence.IdempotencyKeyReusedException.class)
    public ProblemDetail handlePaperSaveIdentityReuse(HttpServletRequest request) {
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(HttpStatus.CONFLICT,
                "This save identity was already used for a different request.");
        problem.setTitle("Idempotency conflict"); problem.setProperty("code", "IDEMPOTENCY_KEY_REUSED");
        problem.setProperty("traceId", traceId(request)); return problem;
    }

    @ExceptionHandler(PaperProjectPersistence.OperationIdReusedException.class)
    public ProblemDetail handlePaperCreateIdentityReuse(HttpServletRequest request) {
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(HttpStatus.CONFLICT,
                "This create identity was already used for a different request.");
        problem.setTitle("Operation identity conflict"); problem.setProperty("code", "OPERATION_ID_REUSED");
        problem.setProperty("traceId", traceId(request)); return problem;
    }

    @ExceptionHandler({PaperProjectPersistence.MutationIntentClosedException.class,
            PaperProjectPersistence.IdempotencyReceiptExpiredException.class})
    public ProblemDetail handlePaperMutationClosed(HttpServletRequest request) {
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(HttpStatus.CONFLICT,
                "The original Paper mutation is closed and cannot be retried with a new identity.");
        problem.setTitle("Mutation closed"); problem.setProperty("code", "MUTATION_INTENT_CLOSED");
        problem.setProperty("traceId", traceId(request)); return problem;
    }

    @ExceptionHandler(PaperProjectPersistence.MutationWindowClosedException.class)
    public ProblemDetail handlePaperMutationWindowClosed(HttpServletRequest request) {
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(HttpStatus.CONFLICT,
                "The Paper mutation deadline has closed.");
        problem.setTitle("Mutation window closed"); problem.setProperty("code", "MUTATION_WINDOW_CLOSED");
        problem.setProperty("traceId", traceId(request)); return problem;
    }

    @ExceptionHandler(PaperProjectPersistence.InvalidMutationDeadlineException.class)
    public ProblemDetail handlePaperInvalidRequest(RuntimeException exception, HttpServletRequest request) {
        return validationProblem(request);
    }

    @ExceptionHandler({PaperProjectPersistence.PersistenceUnavailableException.class,
            DatabaseClockWatermark.ClockUnavailableException.class})
    public ProblemDetail handlePaperDependencyUnavailable(RuntimeException exception, HttpServletRequest request) {
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(HttpStatus.SERVICE_UNAVAILABLE,
                "The Paper project service is temporarily unavailable.");
        problem.setTitle("Service unavailable"); problem.setProperty("code", "SERVICE_UNAVAILABLE");
        problem.setProperty("traceId", traceId(request)); return problem;
    }

    @ExceptionHandler(DatabaseClockWatermark.OutcomeUnknownException.class)
    public ProblemDetail handlePaperOutcomeUnknown(DatabaseClockWatermark.OutcomeUnknownException exception,
                                                   HttpServletRequest request) {
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(HttpStatus.SERVICE_UNAVAILABLE,
                "The original Paper mutation outcome could not be confirmed. Retry only with the same identity and request.");
        problem.setTitle("Mutation outcome unresolved");
        problem.setProperty("code", "MUTATION_OUTCOME_UNRESOLVED");
        problem.setProperty("traceId", traceId(request)); return problem;
    }

    @ExceptionHandler(ProjectMetadataPersistence.ProjectNotFoundException.class)
    public ProblemDetail handleProjectRenameNotFound(HttpServletRequest request) {
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(HttpStatus.NOT_FOUND,
                "The requested project was not found.");
        problem.setTitle("Not found"); problem.setProperty("code", "PROJECT_NOT_FOUND");
        problem.setProperty("traceId", traceId(request)); return problem;
    }

    @ExceptionHandler(ProjectMetadataPersistence.MetadataConflictException.class)
    public ProblemDetail handleProjectMetadataConflict(HttpServletRequest request) {
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(HttpStatus.CONFLICT,
                "The project metadata changed. Reload it before trying again.");
        problem.setTitle("Project metadata conflict"); problem.setProperty("code", "METADATA_CONFLICT");
        problem.setProperty("traceId", traceId(request)); return problem;
    }

    @ExceptionHandler(ClientAddressResolver.InvalidForwardedClientAddress.class)
    public ProblemDetail handleInvalidForwardedClientAddress(
            ClientAddressResolver.InvalidForwardedClientAddress exception, HttpServletRequest request) {
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(HttpStatus.BAD_REQUEST,
                "The trusted proxy supplied an invalid client address.");
        problem.setTitle("Invalid client address");
        problem.setProperty("code", "INVALID_CLIENT_ADDRESS");
        problem.setProperty("traceId", traceId(request));
        return problem;
    }

    @ExceptionHandler(BookValidationException.class)
    public ProblemDetail handleBookValidation(BookValidationException exception, HttpServletRequest request) {
        ProblemDetail problem = validationProblem(request);
        problem.setProperty("fieldErrors", List.of(Map.of("field", exception.field(), "code", exception.code(),
                "message", "Enter a valid Book configuration value.")));
        return problem;
    }

    @ExceptionHandler(BrickInputException.class)
    public ProblemDetail handleBrickInput(BrickInputException exception, HttpServletRequest request) {
        ProblemDetail problem = validationProblem(request);
        problem.setProperty("fieldErrors", List.of(Map.of("field", exception.pointer(), "code", exception.code(),
                "message", "Enter a valid supported Brick configuration.")));
        return problem;
    }

    @ExceptionHandler(BrickProjectNotFoundException.class)
    public ProblemDetail handleBrickProjectNotFound(BrickProjectNotFoundException exception, HttpServletRequest request) {
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(HttpStatus.NOT_FOUND,
                "The requested Brick project revision was not found.");
        problem.setTitle("Not found"); problem.setProperty("code", "NOT_FOUND");
        problem.setProperty("traceId", traceId(request)); return problem;
    }

    @ExceptionHandler(BrickRevisionHistoryController.BrickRevisionHistoryRequestInvalidException.class)
    public ProblemDetail handleBrickRevisionHistoryRequestInvalid(HttpServletRequest request) {
        ProblemDetail problem = validationProblem(request);
        problem.setDetail("The Brick revision history request is invalid.");
        return problem;
    }

    @ExceptionHandler(BrickRevisionConflictException.class)
    public ProblemDetail handleBrickRevisionConflict(BrickRevisionConflictException exception, HttpServletRequest request) {
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(HttpStatus.CONFLICT,
                "The Brick project changed. Reload it before saving another revision.");
        problem.setTitle("Revision conflict"); problem.setProperty("code", "REVISION_CONFLICT");
        problem.setProperty("expectedVersion", exception.expected()); problem.setProperty("currentVersion", exception.current());
        problem.setProperty("traceId", traceId(request)); return problem;
    }

    @ExceptionHandler(BrickCatalogueReleaseException.class)
    public ProblemDetail handleBrickCatalogueUnavailable(BrickCatalogueReleaseException exception, HttpServletRequest request) {
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(HttpStatus.SERVICE_UNAVAILABLE,
                "The saved Brick catalogue release is unavailable or failed integrity verification.");
        problem.setTitle("Catalogue release unavailable"); problem.setProperty("code", "CATALOGUE_RELEASE_UNAVAILABLE");
        problem.setProperty("traceId", traceId(request)); return problem;
    }

    @ExceptionHandler(BrickSnapshotIntegrityException.class)
    public ProblemDetail handleBrickSnapshotIntegrity(BrickSnapshotIntegrityException exception, HttpServletRequest request) {
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(HttpStatus.SERVICE_UNAVAILABLE,
                "The saved Brick revision failed integrity verification and cannot be reopened.");
        problem.setTitle("Revision integrity failure"); problem.setProperty("code", "REVISION_INTEGRITY_FAILURE");
        problem.setProperty("traceId", traceId(request)); return problem;
    }

    @ExceptionHandler(BrickRevisionRetentionUnavailableException.class)
    public ProblemDetail handleBrickRetentionUnavailable(BrickRevisionRetentionUnavailableException exception,
                                                          HttpServletRequest request) {
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(HttpStatus.SERVICE_UNAVAILABLE,
                "Brick revision retention is temporarily unavailable.");
        problem.setTitle("Revision retention unavailable"); problem.setProperty("code", "RETENTION_UNAVAILABLE");
        problem.setProperty("traceId", traceId(request)); return problem;
    }

    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ProblemDetail handleValidation(MethodArgumentNotValidException exception, HttpServletRequest request) {
        ProblemDetail problem = validationProblem(request);
        List<Map<String, String>> fieldErrors = exception.getBindingResult().getFieldErrors().stream()
                .map(ApiExceptionHandler::toFieldError)
                .distinct()
                .sorted(Comparator.comparing((Map<String, String> error) -> error.get("field"),
                                ApiExceptionHandler::compareUnicodeScalars)
                        .thenComparing(error -> error.get("code"), ApiExceptionHandler::compareUnicodeScalars)
                        .thenComparing(error -> error.get("message"), ApiExceptionHandler::compareUnicodeScalars))
                .toList();
        problem.setProperty("fieldErrors", fieldErrors);
        return problem;
    }

    @ExceptionHandler(BrickSavedRevisionExportController.BrickExportRequestInvalidException.class)
    public ProblemDetail handleBrickExportRequestInvalid(
            BrickSavedRevisionExportController.BrickExportRequestInvalidException exception,
            HttpServletRequest request) {
        HttpStatus status = HttpStatus.valueOf(exception.status());
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(status,
                status == HttpStatus.PAYLOAD_TOO_LARGE ? "The export request exceeds its size limit." : "The export request is invalid.");
        problem.setTitle(status == HttpStatus.PAYLOAD_TOO_LARGE ? "Request too large" : "Export request rejected");
        problem.setProperty("code", status == HttpStatus.PAYLOAD_TOO_LARGE ? "PAYLOAD_TOO_LARGE" : "VALIDATION_FAILED");
        problem.setProperty("traceId", traceId(request));
        return problem;
    }

    @ExceptionHandler(BrickSavedRevisionExportController.BrickExportNotFoundException.class)
    public ProblemDetail handleBrickExportNotFound(HttpServletRequest request) {
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(HttpStatus.NOT_FOUND,
                "The requested Brick project revision was not found.");
        problem.setTitle("Not found"); problem.setProperty("code", "PROJECT_NOT_FOUND");
        problem.setProperty("traceId", traceId(request));
        return problem;
    }

    @ExceptionHandler(BrickExportFormatUnsupportedException.class)
    public ProblemDetail handleBrickExportUnsupportedFormat(HttpServletRequest request) {
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(HttpStatus.BAD_REQUEST,
                "The requested Brick export format is not supported.");
        problem.setTitle("Export format not supported"); problem.setProperty("code", "FORMAT_NOT_SUPPORTED");
        problem.setProperty("traceId", traceId(request));
        return problem;
    }

    @ExceptionHandler(BrickExportRevisionStaleException.class)
    public ProblemDetail handleBrickExportStale(BrickExportRevisionStaleException exception, HttpServletRequest request) {
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(HttpStatus.CONFLICT,
                "The selected Brick revision is no longer current. Reload the project before exporting.");
        problem.setTitle("Export revision stale"); problem.setProperty("code", "EXPORT_REVISION_STALE");
        problem.setProperty("currentRevisionId", exception.currentRevisionId());
        problem.setProperty("currentVersion", exception.currentVersion());
        problem.setProperty("traceId", traceId(request));
        return problem;
    }

    @ExceptionHandler(BrickExportBlockedException.class)
    public ProblemDetail handleBrickExportBlocked(HttpServletRequest request) {
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(HttpStatus.UNPROCESSABLE_ENTITY,
                "The saved Brick design has blocking findings and cannot be exported.");
        problem.setTitle("Export blocked"); problem.setProperty("code", "EXPORT_BLOCKED");
        problem.setProperty("traceId", traceId(request));
        return problem;
    }

    @ExceptionHandler(BrickExportCapacityException.class)
    public ProblemDetail handleBrickExportCapacity(HttpServletRequest request) {
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(HttpStatus.TOO_MANY_REQUESTS,
                "Brick export capacity is temporarily full. Try again shortly.");
        problem.setTitle("Export capacity reached"); problem.setProperty("code", "RATE_LIMITED");
        problem.setProperty("traceId", traceId(request));
        return problem;
    }

    @ExceptionHandler(BrickExportTimeoutException.class)
    public ProblemDetail handleBrickExportTimeout(HttpServletRequest request) {
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(HttpStatus.GATEWAY_TIMEOUT,
                "Brick export generation did not finish within the local work limit.");
        problem.setTitle("Export timed out"); problem.setProperty("code", "GENERATION_TIMEOUT");
        problem.setProperty("traceId", traceId(request));
        return problem;
    }

    @ExceptionHandler(BrickExportTooLargeException.class)
    public ProblemDetail handleBrickExportTooLarge(HttpServletRequest request) {
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(HttpStatus.PAYLOAD_TOO_LARGE,
                "The completed Brick export exceeds the local artifact limit.");
        problem.setTitle("Export too large"); problem.setProperty("code", "EXPORT_TOO_LARGE");
        problem.setProperty("traceId", traceId(request));
        return problem;
    }

    @ExceptionHandler(HttpMessageNotReadableException.class)
    public ProblemDetail handleMalformedRequest(HttpMessageNotReadableException exception,
                                                HttpServletRequest request) {
        ProblemDetail problem = validationProblem(request);
        problem.setProperty("fieldErrors", List.of());
        return problem;
    }

    @ExceptionHandler(NoResourceFoundException.class)
    public ProblemDetail handleUnknownRoute(NoResourceFoundException exception, HttpServletRequest request) {
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(HttpStatus.NOT_FOUND,
                "The requested resource was not found.");
        problem.setTitle("Not found");
        problem.setProperty("code", "NOT_FOUND");
        problem.setProperty("traceId", traceId(request));
        return problem;
    }

    @ExceptionHandler(DataAccessException.class)
    public ProblemDetail handleDatabaseUnavailable(DataAccessException exception, HttpServletRequest request) {
        String traceId = traceId(request);
        log.error("Database request failed traceId={} exceptionType={}", traceId,
                exception.getClass().getSimpleName());
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(HttpStatus.SERVICE_UNAVAILABLE,
                "The application service is temporarily unavailable.");
        problem.setTitle("Service unavailable");
        problem.setProperty("code", "SERVICE_UNAVAILABLE");
        problem.setProperty("traceId", traceId);
        return problem;
    }

    @ExceptionHandler(CsrfTokenCipher.KeyUnavailable.class)
    public ProblemDetail handleCsrfKeyUnavailable(CsrfTokenCipher.KeyUnavailable exception,
                                                   HttpServletRequest request) {
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(HttpStatus.SERVICE_UNAVAILABLE,
                "Request verification is temporarily unavailable.");
        problem.setTitle("Security control unavailable");
        problem.setProperty("code", "SECURITY_CONTROL_UNAVAILABLE");
        problem.setProperty("traceId", traceId(request));
        return problem;
    }

    @ExceptionHandler(CsrfTokenCipher.InvalidCiphertext.class)
    public ProblemDetail handleInvalidCsrfCiphertext(CsrfTokenCipher.InvalidCiphertext exception,
                                                      HttpServletRequest request) {
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(HttpStatus.SERVICE_UNAVAILABLE,
                "Request verification is temporarily unavailable.");
        problem.setTitle("Security control unavailable");
        problem.setProperty("code", "SECURITY_CONTROL_UNAVAILABLE");
        problem.setProperty("traceId", traceId(request));
        return problem;
    }

    @ExceptionHandler(PersistentRateLimiter.ControlUnavailable.class)
    public ProblemDetail handleRateLimitUnavailable(PersistentRateLimiter.ControlUnavailable exception,
                                                     HttpServletRequest request) {
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(HttpStatus.SERVICE_UNAVAILABLE,
                "The application service is temporarily unavailable.");
        problem.setTitle("Security control unavailable");
        problem.setProperty("code", "SECURITY_CONTROL_UNAVAILABLE");
        problem.setProperty("traceId", traceId(request));
        return problem;
    }

    @ExceptionHandler(PersistentRateLimiter.Limited.class)
    public ProblemDetail handleRateLimited(PersistentRateLimiter.Limited exception, HttpServletRequest request) {
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(HttpStatus.TOO_MANY_REQUESTS,
                "Too many requests. Try again later.");
        problem.setTitle("Request rate limited");
        problem.setProperty("code", "RATE_LIMITED");
        problem.setProperty("traceId", traceId(request));
        return problem;
    }

    @ExceptionHandler(AuthLifecycleController.BadCredentials.class)
    public ProblemDetail handleBadCredentials(AuthLifecycleController.BadCredentials exception,
                                               HttpServletRequest request) {
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(HttpStatus.UNAUTHORIZED,
                "Email or password is invalid.");
        problem.setTitle("Authentication failed");
        problem.setProperty("code", "AUTHENTICATION_FAILED");
        problem.setProperty("traceId", traceId(request));
        return problem;
    }

    @ExceptionHandler(AccountLifecycleController.InvalidVerificationToken.class)
    public ProblemDetail handleInvalidVerificationToken(AccountLifecycleController.InvalidVerificationToken exception,
                                                         HttpServletRequest request) {
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(HttpStatus.BAD_REQUEST,
                "The verification credential is invalid or expired.");
        problem.setTitle("Verification failed");
        problem.setProperty("code", "REGISTRATION_TOKEN_INVALID");
        problem.setProperty("traceId", traceId(request));
        return problem;
    }

    @ExceptionHandler(AccountLifecycleController.InvalidResetToken.class)
    public ProblemDetail handleInvalidResetToken(AccountLifecycleController.InvalidResetToken exception,
                                                  HttpServletRequest request) {
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(HttpStatus.BAD_REQUEST,
                "The reset credential is invalid or expired.");
        problem.setTitle("Reset failed");
        problem.setProperty("code", "RESET_TOKEN_INVALID");
        problem.setProperty("traceId", traceId(request));
        return problem;
    }

    @ExceptionHandler(AccountLifecycleController.InvalidPasswordInput.class)
    public ProblemDetail handlePasswordPolicy(AccountLifecycleController.InvalidPasswordInput exception, HttpServletRequest request) {
        ProblemDetail problem = validationProblem(request);
        problem.setProperty("fieldErrors", List.of(Map.of("field", exception.pointer(), "code", "INVALID_VALUE",
                "message", "Password does not meet the required length and encoding constraints.")));
        return problem;
    }

    @ExceptionHandler(Exception.class)
    public ProblemDetail handleUnexpected(Exception exception, HttpServletRequest request) {
        String traceId = traceId(request);
        log.error("Unhandled request failure traceId={} exceptionType={}", traceId,
                exception.getClass().getSimpleName());
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(HttpStatus.INTERNAL_SERVER_ERROR,
                "The request could not be completed.");
        problem.setTitle("Internal error");
        problem.setProperty("code", "INTERNAL_ERROR");
        problem.setProperty("traceId", traceId);
        return problem;
    }

    private static String traceId(HttpServletRequest request) {
        Object value = request.getAttribute(RequestTraceFilter.TRACE_ID_ATTRIBUTE);
        return value instanceof String id ? id : "unavailable";
    }

    private static ProblemDetail validationProblem(HttpServletRequest request) {
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(HttpStatus.BAD_REQUEST,
                "Correct the highlighted fields and try again.");
        problem.setType(java.net.URI.create("https://makerverse.invalid/problems/validation"));
        problem.setTitle("Request validation failed");
        problem.setProperty("code", "VALIDATION_FAILED");
        problem.setProperty("traceId", traceId(request));
        return problem;
    }

    private static Map<String, String> toFieldError(FieldError error) {
        return Map.of(
                "field", toJsonPointer(error.getField()),
                "code", "INVALID_VALUE",
                "message", "Enter a valid value.");
    }

    static String toJsonPointer(String field) {
        StringBuilder pointer = new StringBuilder();
        StringBuilder segment = new StringBuilder();
        for (int index = 0; index < field.length(); index++) {
            char current = field.charAt(index);
            if (current == '.') {
                appendPointerSegment(pointer, segment.toString());
                segment.setLength(0);
            } else if (current == '[') {
                appendPointerSegment(pointer, segment.toString());
                segment.setLength(0);
                int end = field.indexOf(']', index + 1);
                if (end < 0) {
                    segment.append(current);
                    continue;
                }
                String token = field.substring(index + 1, end);
                if (token.length() >= 2 &&
                        ((token.charAt(0) == '\'' && token.charAt(token.length() - 1) == '\'') ||
                         (token.charAt(0) == '"' && token.charAt(token.length() - 1) == '"'))) {
                    token = token.substring(1, token.length() - 1);
                }
                appendPointerSegment(pointer, token);
                index = end;
            } else if (current != ']') {
                segment.append(current);
            }
        }
        appendPointerSegment(pointer, segment.toString());
        return pointer.toString();
    }

    private static void appendPointerSegment(StringBuilder pointer, String segment) {
        if (!segment.isEmpty()) {
            pointer.append('/').append(segment.replace("~", "~0").replace("/", "~1"));
        }
    }

    static int compareUnicodeScalars(String left, String right) {
        int leftIndex = 0;
        int rightIndex = 0;
        while (leftIndex < left.length() && rightIndex < right.length()) {
            int comparison = Integer.compare(left.codePointAt(leftIndex), right.codePointAt(rightIndex));
            if (comparison != 0) return comparison;
            leftIndex += Character.charCount(left.codePointAt(leftIndex));
            rightIndex += Character.charCount(right.codePointAt(rightIndex));
        }
        if (leftIndex == left.length() && rightIndex == right.length()) return 0;
        return leftIndex == left.length() ? -1 : 1;
    }
}
