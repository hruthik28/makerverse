package com.makerverse.platform.book;

import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import com.makerverse.platform.projects.BookMutationCoordinator;

@RestControllerAdvice
public final class BookPersistenceErrors {
    @ExceptionHandler(BookMutationCoordinator.InvalidIdentity.class)
    ProblemDetail identity() { return problem(HttpStatus.BAD_REQUEST, "BOOK_MUTATION_IDENTITY_INVALID", "A valid mutation identity and deadline are required."); }
    @ExceptionHandler(BookProjectPersistence.NotFound.class)
    ProblemDetail notFound() { return problem(HttpStatus.NOT_FOUND, "BOOK_NOT_FOUND", "Book project or revision not found."); }

    @ExceptionHandler(BookProjectPersistence.Conflict.class)
    ProblemDetail conflict(BookProjectPersistence.Conflict conflict) {
        ProblemDetail p = problem(HttpStatus.CONFLICT, "BOOK_REVISION_CONFLICT", "The saved revision has changed.");
        p.setProperty("currentVersion", conflict.currentVersion);
        return p;
    }

    @ExceptionHandler(BookSavedRevisionExportController.InvalidExport.class)
    ProblemDetail invalid() { return problem(HttpStatus.BAD_REQUEST, "BOOK_EXPORT_INVALID", "Invalid Book export request."); }

    @ExceptionHandler(BookSavedRevisionExportController.NonFit.class)
    ProblemDetail nonFit() { return problem(HttpStatus.UNPROCESSABLE_CONTENT, "BOOK_EXPORT_NON_FIT", "The sheet does not fit the printable area."); }

    @ExceptionHandler(BookSavedRevisionExportController.Busy.class)
    ProblemDetail busy() { return problem(HttpStatus.SERVICE_UNAVAILABLE, "BOOK_EXPORT_CAPACITY", "Book export capacity exceeded."); }

    @ExceptionHandler(BookProjectPersistence.IntegrityFailure.class)
    ProblemDetail integrity() { return problem(HttpStatus.INTERNAL_SERVER_ERROR, "BOOK_SNAPSHOT_INVALID", "The saved Book revision could not be verified."); }

    private static ProblemDetail problem(HttpStatus status, String code, String detail) {
        ProblemDetail p = ProblemDetail.forStatusAndDetail(status, detail);
        p.setProperty("code", code);
        return p;
    }
}
