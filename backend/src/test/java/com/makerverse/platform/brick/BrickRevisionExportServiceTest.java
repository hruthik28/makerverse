package com.makerverse.platform.brick;

import com.makerverse.brick.BrickCatalogueRelease;
import com.makerverse.brick.BrickDesign;
import com.makerverse.brick.BrickPlacement;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.ArrayBlockingQueue;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.*;

class BrickRevisionExportServiceTest {
    private static final BrickCatalogueRelease RELEASE = BrickCatalogueRelease.t10Candidate();
    private static final UUID PROJECT = UUID.fromString("60000000-0000-4000-8000-000000000001");
    private static final UUID REVISION = UUID.fromString("60000000-0000-4000-8000-000000000002");
    private static final String DIGEST = java.util.HexFormat.of().formatHex(RELEASE.contentSha256());

    @Test
    void completedResultsCanBeReusedWhileBothWorkersAreStillInAfterExecute() throws Exception {
        verifyHandoffBoundary(false);
    }

    @Test
    void shutdownCancelsAdmittedWorkWaitingForWorkerHandoff() throws Exception {
        verifyHandoffBoundary(true);
    }

    @Test
    void directHandoffRejectsAfterBothResultsArePublishedBeforeWorkersAreAvailable() throws Exception {
        var started = new CountDownLatch(2);
        var complete = new CountDownLatch(1);
        var transitioning = new CountDownLatch(2);
        var resume = new CountDownLatch(1);
        var executor = new ThreadPoolExecutor(2, 2, 0, TimeUnit.MILLISECONDS,
                new java.util.concurrent.SynchronousQueue<>()) {
            @Override protected void afterExecute(Runnable task, Throwable failure) {
                transitioning.countDown();
                try { resume.await(); }
                catch (InterruptedException interrupted) { Thread.currentThread().interrupt(); }
            }
        };
        try {
            java.util.concurrent.Callable<Integer> work = () -> {
                started.countDown();
                complete.await();
                return 1;
            };
            var first = executor.submit(work);
            var second = executor.submit(work);
            assertTrue(started.await(2, TimeUnit.SECONDS));
            complete.countDown();
            assertEquals(1, first.get(2, TimeUnit.SECONDS));
            assertEquals(1, second.get(2, TimeUnit.SECONDS));
            assertTrue(transitioning.await(2, TimeUnit.SECONDS));
            assertThrows(java.util.concurrent.RejectedExecutionException.class, () -> executor.submit(work));
        } finally {
            complete.countDown();
            resume.countDown();
            executor.shutdownNow();
        }
        assertTrue(executor.awaitTermination(2, TimeUnit.SECONDS));
    }

    private void verifyHandoffBoundary(boolean shutdown) throws Exception {
        var entered = new CountDownLatch(2);
        var finish = new CountDownLatch(1);
        var transitioning = new CountDownLatch(2);
        var resumeWorkers = new CountDownLatch(1);
        var queued = new CountDownLatch(1);
        var submissions = new AtomicInteger();
        var configured = BrickRevisionExportService.newExecutor(2);
        var handoffQueue = configured.getQueue();
        configured.shutdown();
        var executor = new ThreadPoolExecutor(2, 2, 0, TimeUnit.MILLISECONDS, handoffQueue) {
            @Override public void execute(Runnable task) {
                super.execute(task);
                if (submissions.incrementAndGet() == 3) queued.countDown();
            }
            @Override protected void afterExecute(Runnable task, Throwable failure) {
                transitioning.countDown();
                try { resumeWorkers.await(); }
                catch (InterruptedException interrupted) { Thread.currentThread().interrupt(); }
            }
        };
        var service = new BrickRevisionExportService((id, version) -> {
            entered.countDown();
            try { finish.await(); }
            catch (InterruptedException interrupted) {
                Thread.currentThread().interrupt();
                throw new BrickExportTimeoutException();
            }
            return RELEASE;
        }, 10_000_000, 10, 2, executor);
        try (var callers = Executors.newFixedThreadPool(3)) {
            var saved = saved(design("handoff", List.of(placement("a", 0))));
            try {
                var first = callers.submit(() -> service.generate(saved, BrickRevisionExportService.Format.CSV));
                var second = callers.submit(() -> service.generate(saved, BrickRevisionExportService.Format.CSV));
                assertTrue(entered.await(2, TimeUnit.SECONDS));
                finish.countDown();
                assertArrayEquals(first.get(2, TimeUnit.SECONDS).bytes(), second.get(2, TimeUnit.SECONDS).bytes());
                assertTrue(transitioning.await(2, TimeUnit.SECONDS), "both workers must still be transitioning");
                var third = callers.submit(() -> service.generate(saved, BrickRevisionExportService.Format.CSV));
                assertTrue(queued.await(2, TimeUnit.SECONDS), "the next admission must reach the bounded queue");
                if (shutdown) {
                    service.stop();
                    var error = assertThrows(java.util.concurrent.ExecutionException.class,
                            () -> third.get(2, TimeUnit.SECONDS));
                    assertInstanceOf(BrickExportTimeoutException.class, error.getCause());
                } else {
                    resumeWorkers.countDown();
                    assertArrayEquals(first.get().bytes(), third.get(2, TimeUnit.SECONDS).bytes());
                }
            } finally {
                finish.countDown();
                resumeWorkers.countDown();
                service.stop();
            }
        }
        assertTrue(executor.awaitTermination(2, TimeUnit.SECONDS));
        assertEquals(0, service.lifecycle().callers());
        assertTrue(executor.getQueue().isEmpty());
    }

    @Test
    void timedOutUncooperativeWorkerRetainsAdmissionUntilItExits() throws Exception {
        var entered = new CountDownLatch(1);
        var release = new CountDownLatch(1);
        var exited = new CountDownLatch(1);
        var calls = new AtomicInteger();
        var executor = new ThreadPoolExecutor(1, 1, 0, TimeUnit.MILLISECONDS, new ArrayBlockingQueue<>(1)) {
            @Override protected void afterExecute(Runnable task, Throwable failure) { exited.countDown(); }
        };
        var service = new BrickRevisionExportService((id, version) -> {
            if (calls.incrementAndGet() == 1) {
                entered.countDown();
                boolean done = false;
                while (!done) {
                    try { release.await(); done = true; }
                    catch (InterruptedException ignored) { /* model an uncooperative dependency */ }
                }
            }
            return RELEASE;
        }, 10_000_000, 1, 1, executor);
        try (var callers = Executors.newSingleThreadExecutor()) {
            var saved = saved(design("timeout", List.of(placement("a", 0))));
            try {
                var first = callers.submit(() -> assertThrows(BrickExportTimeoutException.class,
                        () -> service.generate(saved, BrickRevisionExportService.Format.CSV)));
                assertTrue(entered.await(2, TimeUnit.SECONDS));
                assertNotNull(first.get(3, TimeUnit.SECONDS));
                assertThrows(BrickExportCapacityException.class,
                        () -> service.generate(saved, BrickRevisionExportService.Format.CSV));
                release.countDown();
                assertTrue(exited.await(2, TimeUnit.SECONDS));
                assertTrue(service.generate(saved, BrickRevisionExportService.Format.CSV).bytes().length > 0);
            } finally { release.countDown(); service.stop(); }
        }
        assertTrue(executor.awaitTermination(2, TimeUnit.SECONDS));
        assertEquals(0, service.lifecycle().callers());
    }

    @Test
    void bothFormatsAreDeterministicAndCarryTheExactSavedIdentity() {
        BrickRevisionExportService service = new BrickRevisionExportService((id, version) -> RELEASE);
        try {
            var saved = saved(design("sample", List.of(placement("a", 0), placement("b", 1))));
            var csv = service.generate(saved, BrickRevisionExportService.Format.CSV);
            var csvAgain = service.generate(saved, BrickRevisionExportService.Format.CSV);
            assertArrayEquals(csv.bytes(), csvAgain.bytes());
            String csvText = new String(csv.bytes(), java.nio.charset.StandardCharsets.UTF_8);
            assertTrue(csvText.startsWith("# MAKERVERSE BRICK SAVED REVISION EXPORT v1\r\n"));
            assertTrue(csvText.contains("# projectId: " + PROJECT));
            assertTrue(csvText.contains("# revisionId: " + REVISION));
            assertTrue(csvText.contains("# revisionVersion: 4"));
            assertTrue(csvText.contains("# catalogueReleaseId: " + RELEASE.releaseId()));
            assertTrue(csvText.contains("# catalogueVersion: 1"));
            assertTrue(csvText.contains("# catalogueDigest: " + DIGEST));
            assertTrue(csvText.contains("partId,description,color,requiredQuantity,availableQuantity,missingQuantity\r\n"));

            var pdf = service.generate(saved, BrickRevisionExportService.Format.PDF);
            var pdfAgain = service.generate(saved, BrickRevisionExportService.Format.PDF);
            assertArrayEquals(pdf.bytes(), pdfAgain.bytes());
            assertEquals("application/pdf", pdf.mediaType());
            String pdfText = new String(pdf.bytes(), java.nio.charset.StandardCharsets.US_ASCII);
            assertTrue(pdfText.startsWith("%PDF-1.4"));
            assertTrue(pdfText.contains("Project ID: " + PROJECT));
            assertTrue(pdfText.contains("Revision ID: " + REVISION));
            assertTrue(pdfText.contains("Revision version: 4"));
            assertTrue(pdfText.contains("Catalogue release ID: " + RELEASE.releaseId()));
            assertTrue(pdfText.contains("Catalogue digest: " + DIGEST));
            assertTrue(pdfText.contains("not physically validated"));
        } finally { service.stop(); }
    }

    @Test
    void blockedSavedDesignProducesNoArtifact() {
        BrickRevisionExportService service = new BrickRevisionExportService((id, version) -> RELEASE);
        try {
            BrickDesign blocked = new BrickDesign("blocked", List.of(placement("a", 0), placement("b", 0)), Map.of());
            var error = assertThrows(BrickExportBlockedException.class,
                    () -> service.generate(saved(blocked), BrickRevisionExportService.Format.PDF));
            assertNotNull(error);
        } finally { service.stop(); }
    }

    @Test
    void outputLimitIsEnforcedBeforeAnArtifactIsReturned() {
        BrickRevisionExportService service = new BrickRevisionExportService((id, version) -> RELEASE, 128, 2, 1);
        try {
            assertThrows(BrickExportTooLargeException.class,
                    () -> service.generate(saved(design("sample", List.of(placement("a", 0)))),
                            BrickRevisionExportService.Format.CSV));
        } finally { service.stop(); }
    }

    @Test
    void maximumExistingLocalPlacementCandidateFitsTheRecommendedArtifactBudgetAndDeadline() {
        var placements = new java.util.ArrayList<BrickPlacement>(2_000);
        for (int i = 0; i < 2_000; i++) {
            String id = String.format(java.util.Locale.ROOT, "%08x-0000-4000-8000-%012x", i + 1, i + 1L);
            placements.add(new BrickPlacement(id, "unit", "red", 0, 0, i, 0));
        }
        var maximumCandidate = saved(design("maximum-local-candidate", placements));
        BrickRevisionExportService service = new BrickRevisionExportService((id, version) -> RELEASE);
        try {
            for (int run = 1; run <= 3; run++) {
                long started = System.nanoTime();
                var csv = service.generate(maximumCandidate, BrickRevisionExportService.Format.CSV);
                long csvNanos = System.nanoTime() - started;
                started = System.nanoTime();
                var pdf = service.generate(maximumCandidate, BrickRevisionExportService.Format.PDF);
                long pdfNanos = System.nanoTime() - started;
                assertTrue(csv.bytes().length < BrickRevisionExportService.MAX_ARTIFACT_BYTES);
                assertTrue(pdf.bytes().length < BrickRevisionExportService.MAX_ARTIFACT_BYTES);
                assertTrue(TimeUnit.NANOSECONDS.toSeconds(csvNanos + pdfNanos)
                                < BrickRevisionExportService.GENERATION_TIMEOUT_SECONDS,
                        "the 2,000-placement candidate should finish inside the configured local work deadline");
                System.out.printf(java.util.Locale.ROOT,
                        "Local Brick export candidate run %d: placements=2000 csvBytes=%d pdfBytes=%d csvMs=%.3f pdfMs=%.3f%n",
                        run, csv.bytes().length, pdf.bytes().length, csvNanos / 1_000_000.0, pdfNanos / 1_000_000.0);
            }
        } finally { service.stop(); }
    }

    @Test
    void concurrentLocalCandidateExportsCompleteWithoutChangingArtifacts() throws Exception {
        var placements = new java.util.ArrayList<BrickPlacement>(2_000);
        for (int i = 0; i < 2_000; i++) {
            String id = String.format(java.util.Locale.ROOT, "%08x-0000-4000-8000-%012x", i + 1, i + 1L);
            placements.add(new BrickPlacement(id, "unit", "red", 0, 0, i, 0));
        }
        var candidate = saved(design("concurrent-local-candidate", placements));
        var service = new BrickRevisionExportService((id, version) -> RELEASE);
        var start = new CountDownLatch(1);
        try (var callers = Executors.newFixedThreadPool(2)) {
            var first = callers.submit(() -> { start.await(); return service.generate(candidate, BrickRevisionExportService.Format.PDF).bytes(); });
            var second = callers.submit(() -> { start.await(); return service.generate(candidate, BrickRevisionExportService.Format.PDF).bytes(); });
            long started = System.nanoTime();
            start.countDown();
            byte[] a = first.get(60, TimeUnit.SECONDS);
            byte[] b = second.get(60, TimeUnit.SECONDS);
            assertArrayEquals(a, b);
            assertTrue(a.length < BrickRevisionExportService.MAX_ARTIFACT_BYTES);
            System.out.printf(java.util.Locale.ROOT,
                    "Local concurrent Brick PDF candidate: placements=2000 callers=2 bytes=%d elapsedMs=%.3f processVmHwmKiB=%s%n",
                    a.length, (System.nanoTime() - started) / 1_000_000.0, processHighWaterKiB());
        } finally { start.countDown(); service.stop(); }
    }

    private static String processHighWaterKiB() {
        // Linux reports the JVM process's lifetime high-water mark, including other tests.
        try (var lines = java.nio.file.Files.lines(java.nio.file.Path.of("/proc/self/status"))) {
            return lines.filter(line -> line.startsWith("VmHWM:"))
                    .map(line -> line.replace("VmHWM:", "").replace("kB", "").trim())
                    .findFirst().orElse("unavailable");
        } catch (java.io.IOException | SecurityException unavailable) {
            return "unavailable";
        }
    }

    @Test
    void shutdownCancelsCallersEvenWhenWorkerIgnoresInterruption() throws Exception {
        CountDownLatch entered = new CountDownLatch(1), release = new CountDownLatch(1);
        var service = new BrickRevisionExportService((id, version) -> {
            entered.countDown();
            boolean done = false;
            while (!done) {
                try { release.await(); done = true; }
                catch (InterruptedException ignored) { /* simulate an uncooperative dependency */ }
            }
            return RELEASE;
        }, 10_000_000, 10, 1);
        try (var caller = Executors.newSingleThreadExecutor()) {
            var result = caller.submit(() -> assertThrows(BrickExportTimeoutException.class,
                    () -> service.generate(saved(design("shutdown", List.of(placement("a", 0)))),
                            BrickRevisionExportService.Format.PDF)));
            assertTrue(entered.await(2, TimeUnit.SECONDS));
            service.stop();
            try { assertNotNull(result.get(2, TimeUnit.SECONDS)); }
            finally { release.countDown(); }
        } finally { release.countDown(); service.stop(); }
    }

    @Test
    void shutdownCancelsConcurrentExportsAndTerminatesWorkers() throws Exception {
        CountDownLatch entered = new CountDownLatch(2), interrupted = new CountDownLatch(2);
        var service = new BrickRevisionExportService((id, version) -> {
            entered.countDown();
            try { new CountDownLatch(1).await(); }
            catch (InterruptedException stop) {
                interrupted.countDown();
                Thread.currentThread().interrupt();
                throw new BrickExportTimeoutException();
            }
            return RELEASE;
        }, 10_000_000, 10, 2);
        try (var callers = Executors.newFixedThreadPool(2)) {
            var saved = saved(design("shutdown", List.of(placement("a", 0))));
            var first = callers.submit(() -> assertThrows(BrickExportTimeoutException.class,
                    () -> service.generate(saved, BrickRevisionExportService.Format.PDF)));
            var second = callers.submit(() -> assertThrows(BrickExportTimeoutException.class,
                    () -> service.generate(saved, BrickRevisionExportService.Format.CSV)));
            assertTrue(entered.await(2, TimeUnit.SECONDS));
            service.stop();
            assertTrue(interrupted.await(2, TimeUnit.SECONDS));
            assertNotNull(first.get(2, TimeUnit.SECONDS));
            assertNotNull(second.get(2, TimeUnit.SECONDS));
            long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(2);
            while (!service.lifecycle().terminated() && System.nanoTime() < deadline) Thread.sleep(5);
            assertTrue(service.lifecycle().terminated());
            assertEquals(0, service.lifecycle().callers());
            assertEquals(0, service.lifecycle().activeWorkers());
        } finally { service.stop(); }
    }

    @Test
    void shutdownInterruptsAnInFlightGenerationWithoutReturningAnArtifact() throws Exception {
        CountDownLatch entered = new CountDownLatch(1), interrupted = new CountDownLatch(1);
        BrickRevisionExportService service = new BrickRevisionExportService((id, version) -> {
            entered.countDown();
            try { new CountDownLatch(1).await(); }
            catch (InterruptedException stop) {
                interrupted.countDown();
                Thread.currentThread().interrupt();
                throw new BrickExportTimeoutException();
            }
            return RELEASE;
        }, 10_000_000, 10, 1);
        try (var caller = Executors.newSingleThreadExecutor()) {
            var result = caller.submit(() -> assertThrows(BrickExportTimeoutException.class,
                    () -> service.generate(saved(design("shutdown", List.of(placement("a", 0)))),
                            BrickRevisionExportService.Format.PDF)));
            assertTrue(entered.await(2, TimeUnit.SECONDS));
            service.stop();
            assertTrue(interrupted.await(2, TimeUnit.SECONDS));
            assertNotNull(result.get(2, TimeUnit.SECONDS));
        } finally { service.stop(); }
    }

    @Test
    void generationCapacityIsBoundedAndTimedOutWorkFailsClosed() throws Exception {
        CountDownLatch entered = new CountDownLatch(2), release = new CountDownLatch(1);
        BrickCatalogueResolver blocking = (id, version) -> {
            entered.countDown();
            try {
                if (!release.await(3, TimeUnit.SECONDS)) throw new IllegalStateException("test gate timed out");
            } catch (InterruptedException interrupted) {
                Thread.currentThread().interrupt();
                throw new BrickExportTimeoutException();
            }
            return RELEASE;
        };
        BrickRevisionExportService service = new BrickRevisionExportService(blocking, 10_000_000, 1, 2);
        try (var callers = Executors.newFixedThreadPool(2)) {
            var saved = saved(design("sample", List.of(placement("a", 0))));
            var first = callers.submit(() -> service.generate(saved, BrickRevisionExportService.Format.CSV));
            var second = callers.submit(() -> service.generate(saved, BrickRevisionExportService.Format.CSV));
            assertTrue(entered.await(2, TimeUnit.SECONDS));
            assertThrows(BrickExportCapacityException.class,
                    () -> service.generate(saved, BrickRevisionExportService.Format.CSV));
            release.countDown();
            assertFalse(first.get(2, TimeUnit.SECONDS).bytes().length == 0);
            assertFalse(second.get(2, TimeUnit.SECONDS).bytes().length == 0);
        } finally { release.countDown(); service.stop(); }

        CountDownLatch timeoutEntered = new CountDownLatch(1), timeoutGate = new CountDownLatch(1);
        BrickRevisionExportService timed = new BrickRevisionExportService((id, version) -> {
            timeoutEntered.countDown();
            try { timeoutGate.await(); }
            catch (InterruptedException interrupted) { Thread.currentThread().interrupt(); throw new BrickExportTimeoutException(); }
            return RELEASE;
        }, 10_000_000, 1, 1);
        try (var caller = Executors.newSingleThreadExecutor()) {
            var future = caller.submit(() -> assertThrows(BrickExportTimeoutException.class,
                    () -> timed.generate(saved(design("sample", List.of(placement("a", 0)))),
                            BrickRevisionExportService.Format.PDF)));
            assertTrue(timeoutEntered.await(1, TimeUnit.SECONDS));
            future.get(2, TimeUnit.SECONDS);
        } finally { timeoutGate.countDown(); timed.stop(); }
    }

    private static BrickProjectPersistence.SavedBrickRevision saved(BrickDesign design) {
        return new BrickProjectPersistence.SavedBrickRevision(PROJECT, "Private name", 4, 4, REVISION,
                Instant.parse("2026-12-15T10:00:00Z"), RELEASE.version(), RELEASE.releaseId(), DIGEST, design);
    }
    private static BrickDesign design(String id, List<BrickPlacement> placements) { return new BrickDesign(id, placements, Map.of()); }
    private static BrickPlacement placement(String id, int x) {
        return new BrickPlacement(id, "unit", "red", x, 0, 0, 0);
    }
}
