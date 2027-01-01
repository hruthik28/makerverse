package com.makerverse.platform.exports;

import java.time.Duration;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.*;
import java.util.function.Supplier;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

/** Bounded disposable workers. Cancellation never removes a running job from accounting. */
final class ExportWorkerPool {
    static final Duration SAMPLE_INTERVAL = Duration.ofMillis(50);
    private static final System.Logger LOG = System.getLogger(ExportWorkerPool.class.getName());
    private final ThreadPoolExecutor workers = new ThreadPoolExecutor(2, 2, 30, TimeUnit.SECONDS,
            new SynchronousQueue<>(), r -> daemon(r, "makerverse-disposable-export"));
    private final ScheduledExecutorService sampler = Executors.newSingleThreadScheduledExecutor(
            r -> daemon(r, "makerverse-export-rss"));
    private final Supplier<Optional<ExportMemoryBudget.Sample>> probe;
    private final Map<Long, Job<?>> jobs = new HashMap<>();
    private long sequence;
    private boolean closed;

    ExportWorkerPool(Supplier<Optional<ExportMemoryBudget.Sample>> probe) {
        this.probe = probe;
        workers.allowCoreThreadTimeOut(true);
        sampler.scheduleWithFixedDelay(this::sampleActive, 50, 50, TimeUnit.MILLISECONDS);
    }

    private static Thread daemon(Runnable task, String name) {
        Thread thread = new Thread(task, name);
        thread.setDaemon(true);
        return thread;
    }

    <T> T execute(Callable<T> task, Duration deadline) {
        if (deadline == null || deadline.isNegative() || deadline.isZero() || deadline.compareTo(Duration.ofSeconds(30)) > 0)
            throw new IllegalArgumentException("Export deadline must be positive and at most 30 seconds");
        Job<T> job;
        synchronized (this) {
            if (closed) throw unavailable("Export workers closed");
            if (jobs.size() >= 2) throw new ResponseStatusException(HttpStatus.TOO_MANY_REQUESTS, "Export capacity exhausted");
            var sample = observe().orElseThrow(() -> unavailable("Export memory measurement unavailable"));
            if (!sample.belowThreshold()) throw unavailable("Export memory budget exceeded");
            job = new Job<>(++sequence, () -> {
                T result = task.call();
                var finalSample = observe().orElseThrow(() -> unavailable("Export memory measurement unavailable"));
                if (!finalSample.belowThreshold()) throw unavailable("Export memory budget exceeded");
                return result;
            });
            job.record(sample);
            jobs.put(job.id, job);
            try { workers.execute(job); }
            catch (RejectedExecutionException busy) {
                jobs.remove(job.id);
                throw new ResponseStatusException(HttpStatus.TOO_MANY_REQUESTS, "Export capacity exhausted");
            }
        }
        try { return job.get(deadline.toNanos(), TimeUnit.NANOSECONDS); }
        catch (TimeoutException timeout) {
            job.requestCancel("deadline");
            throw unavailable("Export deadline exceeded");
        } catch (CancellationException cancelled) {
            throw unavailable("Export cancelled");
        } catch (InterruptedException interrupted) {
            job.requestCancel("caller-interrupted");
            Thread.currentThread().interrupt();
            throw unavailable("Export interrupted");
        } catch (ExecutionException failure) {
            if (failure.getCause() instanceof RuntimeException runtime) throw runtime;
            throw new IllegalStateException("Export failed", failure.getCause());
        }
    }

    private Optional<ExportMemoryBudget.Sample> observe() {
        try { return java.util.Objects.requireNonNull(probe.get()); }
        catch (RuntimeException unavailable) { return Optional.empty(); }
    }

    private synchronized void sampleActive() {
        if (jobs.isEmpty()) return;
        var sample = observe();
        for (var job : jobs.values()) {
            sample.ifPresent(job::record);
            if (sample.isEmpty() || !sample.get().belowThreshold()) job.requestCancel("memory-pressure-or-unavailable");
            if (job.cancelledAt != 0 && !job.reportedStuck && System.nanoTime() - job.cancelledAt > TimeUnit.SECONDS.toNanos(5)) {
                job.reportedStuck = true;
                LOG.log(System.Logger.Level.WARNING, "export id={0} remains active after cancellation", job.id);
            }
        }
    }

    private synchronized void exited(Job<?> job) {
        observe().ifPresent(job::record);
        jobs.remove(job.id);
        LOG.log(System.Logger.Level.INFO, "export id={0} peakSampledRssBytes={1} minLimitBytes={2} samples={3} cancelled={4} intervalMs=50 processHwmBytes={5} peakCgroupCurrentBytes={6}",
                job.id, job.peak, job.minLimit, job.samples, job.isCancelled(), job.highWater, job.cgroupPeak);
        if (closed && jobs.isEmpty()) sampler.shutdown();
    }

    synchronized int activeWorkers() { return jobs.size(); }

    boolean close(Duration wait) {
        synchronized (this) {
            closed = true;
            jobs.values().forEach(job -> job.requestCancel("shutdown"));
            workers.shutdownNow();
            if (jobs.isEmpty()) sampler.shutdown();
        }
        try { return workers.awaitTermination(wait.toMillis(), TimeUnit.MILLISECONDS); }
        catch (InterruptedException interrupted) { Thread.currentThread().interrupt(); return false; }
    }

    private static ResponseStatusException unavailable(String reason) {
        return new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE, reason);
    }

    private final class Job<T> extends FutureTask<T> {
        final long id;
        long peak;
        long minLimit = Long.MAX_VALUE;
        long samples;
        long highWater = -1;
        long cgroupPeak = -1;
        volatile long cancelledAt;
        boolean reportedStuck;
        Job(long id, Callable<T> task) { super(task); this.id = id; }
        void requestCancel(String reason) {
            if (cancel(true)) {
                cancelledAt = System.nanoTime();
                LOG.log(System.Logger.Level.WARNING, "export id={0} cancellation requested reason={1}", id, reason);
            }
        }
        void record(ExportMemoryBudget.Sample sample) {
            peak = Math.max(peak, sample.rssBytes());
            minLimit = Math.min(minLimit, sample.limitBytes());
            samples++;
            highWater = Math.max(highWater, sample.processHighWaterBytes());
            cgroupPeak = Math.max(cgroupPeak, sample.cgroupCurrentBytes());
        }
        @Override public void run() {
            try { super.run(); }
            finally { exited(this); }
        }
    }
}
