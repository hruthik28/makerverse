package com.makerverse.platform.book;

import com.makerverse.book.BookDesignDeriver;
import com.makerverse.book.BookPrintExporter;
import com.makerverse.book.BookSheetFit;
import com.makerverse.book.BookSheetFitAssessor;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Profile;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.stereotype.Service;

import java.util.UUID;
import java.util.concurrent.Semaphore;

/** Exports the exact owner-verified current Book revision in the disposable environment. */
@Service
@Profile({"makerverse-disposable-e2e", "persistent-acceptance", "production-studios"})
@ConditionalOnProperty(name = {"makerverse.book.persistence.enabled", "makerverse.book.export.enabled"}, havingValue = "true")
public final class BookSavedRevisionExportController {
    private static final int MAX_BYTES = 8 * 1024 * 1024;
    private final Semaphore slots = new Semaphore(2);
    private final BookProjectPersistence persistence;

    public record Request(UUID revisionId, String format) { }

    public BookSavedRevisionExportController(BookProjectPersistence persistence) {
        this.persistence = persistence;
    }

    public boolean owns(UUID owner, UUID project) { return persistence.owns(owner, project); }

    public ResponseEntity<byte[]> export(UUID owner, UUID projectId, Request input, HttpServletRequest request) {
        if (!request.getParameterMap().isEmpty() || input == null || input.revisionId() == null) throw new InvalidExport();
        var saved = persistence.currentForExport(owner, projectId, input.revisionId());
        if (!("PDF".equals(input.format()) || "SVG".equals(input.format()))) throw new InvalidExport();
        var config = BookCalculationController.configuration(saved.configuration());
        var design = new BookDesignDeriver().derive(config);
        var fit = new BookSheetFitAssessor().assess(design.imposition(), BookCalculationController.margins(saved.configuration().margins()));
        if (fit.status() != BookSheetFit.Status.FITS) throw new NonFit();
        if (!slots.tryAcquire()) throw new Busy();
        try {
            boolean pdf = "PDF".equals(input.format());
            byte[] bytes = pdf ? BookPrintExporter.pdf(config, design)
                    : BookPrintExporter.svgZip(config, design, projectId, saved.revisionVersion());
            if (bytes.length == 0 || bytes.length > MAX_BYTES) throw new Busy();
            String name = "makerverse-book-" + projectId + "-r" + saved.revisionVersion() + (pdf ? ".pdf" : ".zip");
            return ResponseEntity.ok().cacheControl(CacheControl.noStore())
                    .contentType(pdf ? MediaType.APPLICATION_PDF : MediaType.parseMediaType("application/zip"))
                    .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"" + name + "\"")
                    .header("X-Content-Type-Options", "nosniff").body(bytes);
        } finally { slots.release(); }
    }

    public static final class InvalidExport extends RuntimeException { }
    public static final class NonFit extends RuntimeException { }
    public static final class Busy extends RuntimeException { }
}
