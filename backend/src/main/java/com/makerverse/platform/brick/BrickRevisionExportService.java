package com.makerverse.platform.brick;

import com.makerverse.brick.BrickCatalogueRelease;
import com.makerverse.brick.BrickExportLimitException;
import com.makerverse.brick.BrickPartsCsvExporter;
import com.makerverse.brick.BrickSavedExportMetadata;
import com.makerverse.brick.BrickStagedPdfExporter;
import com.makerverse.brick.BrickInputException;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Service;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import jakarta.annotation.PreDestroy;
import java.security.MessageDigest;
import java.util.HexFormat;
import java.util.Objects;
import java.util.HashSet;
import java.util.Set;
import java.util.concurrent.CancellationException;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.FutureTask;
import java.util.concurrent.ArrayBlockingQueue;
import java.util.concurrent.Semaphore;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.ThreadFactory;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicLong;

/** Bounded, in-memory artifact generation from one persistence-verified current Brick revision. */
@Service
@Profile({"makerverse-disposable-e2e", "persistent-acceptance", "production-studios"})
@ConditionalOnProperty(name = {"makerverse.brick.persistence.enabled", "makerverse.brick.export.enabled"},
        havingValue = "true")
public final class BrickRevisionExportService {
    private static final Logger log = LoggerFactory.getLogger(BrickRevisionExportService.class);
    // Local WP12 evaluation candidates only. These are not approved production limits under OD-07.
    static final int MAX_ARTIFACT_BYTES = 10 * 1024 * 1024;
    static final long GENERATION_TIMEOUT_SECONDS = 30;
    static final int MAX_CONCURRENT_GENERATIONS = 2;

    public enum Format { CSV, PDF }
    public record Artifact(byte[] bytes, String mediaType, String extension) {
        public Artifact { bytes = bytes.clone(); }
        @Override public byte[] bytes() { return bytes.clone(); }
    }

    private final BrickCatalogueResolver catalogues;
    private final BrickPartsCsvExporter csv = new BrickPartsCsvExporter();
    private final BrickStagedPdfExporter pdf = new BrickStagedPdfExporter();
    private final ThreadPoolExecutor executor;
    private final int maximumArtifactBytes;
    private final long generationTimeoutSeconds;
    private final Set<ExportTask> inFlight = new HashSet<>();
    private final Semaphore admissions;
    private final AtomicLong sequence = new AtomicLong();

    @Autowired
    public BrickRevisionExportService(BrickCatalogueResolver catalogues) {
        this(catalogues, MAX_ARTIFACT_BYTES, GENERATION_TIMEOUT_SECONDS, MAX_CONCURRENT_GENERATIONS);
    }

    BrickRevisionExportService(BrickCatalogueResolver catalogues, int maximumArtifactBytes,
                               long generationTimeoutSeconds, int maximumConcurrentGenerations) {
        this(catalogues, maximumArtifactBytes, generationTimeoutSeconds, maximumConcurrentGenerations,
                newExecutor(maximumConcurrentGenerations));
    }

    BrickRevisionExportService(BrickCatalogueResolver catalogues, int maximumArtifactBytes,
                               long generationTimeoutSeconds, int maximumConcurrentGenerations,
                               ThreadPoolExecutor executor) {
        this.catalogues = Objects.requireNonNull(catalogues);
        if (maximumArtifactBytes < 1 || generationTimeoutSeconds < 1 || maximumConcurrentGenerations < 1)
            throw new IllegalArgumentException("export limits must be positive");
        this.maximumArtifactBytes = maximumArtifactBytes;
        this.generationTimeoutSeconds = generationTimeoutSeconds;
        this.admissions = new Semaphore(maximumConcurrentGenerations);
        this.executor = Objects.requireNonNull(executor);
    }

    static ThreadPoolExecutor newExecutor(int maximumConcurrentGenerations) {
        if (maximumConcurrentGenerations < 1) throw new IllegalArgumentException("capacity must be positive");
        ThreadFactory factory = runnable -> {
            Thread thread = new Thread(runnable, "makerverse-brick-export");
            thread.setDaemon(true);
            return thread;
        };
        return new ThreadPoolExecutor(maximumConcurrentGenerations, maximumConcurrentGenerations,
                0, TimeUnit.MILLISECONDS, new ArrayBlockingQueue<>(maximumConcurrentGenerations), factory,
                new ThreadPoolExecutor.AbortPolicy());
    }

    // Admission is held until generation actually exits, including after cancellation.
    // The bounded queue absorbs the interval between result publication and worker reuse.
    private final class Admission {
        private final AtomicBoolean released = new AtomicBoolean();
        void release() {
            if (released.compareAndSet(false, true)) admissions.release();
        }
    }

    private final class ExportTask extends FutureTask<Artifact> {
        private final Admission admission;
        ExportTask(BrickProjectPersistence.SavedBrickRevision saved, Format format, long id, Admission admission) {
            super(() -> {
                log.info("Brick export {} worker started", id);
                try { return generateComplete(saved, format); }
                finally {
                    admission.release();
                    log.info("Brick export {} worker exited", id);
                }
            });
            this.admission = admission;
        }
        @Override public void run() {
            try { super.run(); }
            finally { admission.release(); }
        }
        @Override public boolean cancel(boolean interrupt) {
            boolean cancelled = super.cancel(interrupt);
            if (cancelled && executor.remove(this)) admission.release();
            return cancelled;
        }
        void discard() {
            cancel(false);
            admission.release();
        }
    }

    public Artifact generate(BrickProjectPersistence.SavedBrickRevision saved, Format format) {
        Objects.requireNonNull(saved); Objects.requireNonNull(format);
        long id = sequence.incrementAndGet();
        ExportTask work;
        synchronized (inFlight) {
            if (executor.isShutdown() || !admissions.tryAcquire()) throw new BrickExportCapacityException();
            Admission admission = new Admission();
            work = new ExportTask(saved, format, id, admission);
            try {
                executor.execute(work);
                inFlight.add(work);
            } catch (java.util.concurrent.RejectedExecutionException saturated) {
                admission.release();
                throw new BrickExportCapacityException();
            }
        }
        try {
            return work.get(generationTimeoutSeconds, TimeUnit.SECONDS);
        } catch (CancellationException cancelled) {
            throw new BrickExportTimeoutException();
        } catch (java.util.concurrent.TimeoutException timeout) {
            if (work.cancel(true)) log.info("Brick export {} cancelled after deadline", id);
            throw new BrickExportTimeoutException();
        } catch (InterruptedException interrupted) {
            if (work.cancel(true)) log.info("Brick export {} cancelled after caller interruption", id);
            Thread.currentThread().interrupt();
            throw new BrickExportTimeoutException();
        } catch (ExecutionException failure) {
            Throwable cause = failure.getCause();
            if (cause instanceof BrickInputException input && "BLOCKED_DESIGN".equals(input.code()))
                throw new BrickExportBlockedException();
            if (cause instanceof BrickExportLimitException) throw new BrickExportTooLargeException();
            if (cause instanceof RuntimeException runtime) throw runtime;
            throw new IllegalStateException("Brick export generation failed", cause);
        } finally {
            synchronized (inFlight) { inFlight.remove(work); }
        }
    }

    private Artifact generateComplete(BrickProjectPersistence.SavedBrickRevision saved, Format format) {
        BrickCatalogueRelease release = catalogues.resolve(saved.catalogueReleaseId(), saved.catalogueVersion());
        byte[] digest;
        try { digest = HexFormat.of().parseHex(saved.catalogueDigest()); }
        catch (IllegalArgumentException malformed) { throw new BrickCatalogueReleaseException(); }
        if (!MessageDigest.isEqual(digest, release.contentSha256())) throw new BrickCatalogueReleaseException();
        BrickSavedExportMetadata metadata = new BrickSavedExportMetadata(saved.projectId(), saved.revisionId(),
                saved.version(), saved.catalogueReleaseId(), saved.catalogueVersion(), saved.catalogueDigest());
        byte[] bytes = switch (format) {
            case CSV -> csv.exportSavedRevision(saved.design(), release, metadata, maximumArtifactBytes);
            case PDF -> pdf.exportSavedRevision(saved.design(), release, metadata, maximumArtifactBytes);
        };
        if (bytes.length == 0 || bytes.length > maximumArtifactBytes) throw new BrickExportTooLargeException();
        return new Artifact(bytes, format == Format.CSV ? "text/csv; charset=UTF-8" : "application/pdf",
                format.name().toLowerCase(java.util.Locale.ROOT));
    }

    @PreDestroy
    void stop() {
        synchronized (inFlight) {
            for (var work : inFlight) work.cancel(true);
            for (Runnable queued : executor.shutdownNow()) {
                if (queued instanceof ExportTask work) work.discard();
            }
        }
    }

    record Lifecycle(int callers, int activeWorkers, boolean terminated) { }

    Lifecycle lifecycle() {
        synchronized (inFlight) {
            return new Lifecycle(inFlight.size(), executor.getActiveCount(), executor.isTerminated());
        }
    }
}
