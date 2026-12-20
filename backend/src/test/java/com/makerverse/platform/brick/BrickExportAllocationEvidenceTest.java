package com.makerverse.platform.brick;

import com.makerverse.brick.BrickCatalogueRelease;
import com.makerverse.brick.BrickDesign;
import com.makerverse.brick.BrickPlacement;
import org.junit.jupiter.api.Test;

import java.lang.management.ManagementFactory;
import java.time.Instant;
import java.util.ArrayList;
import java.util.HexFormat;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicLong;

import static org.junit.jupiter.api.Assertions.*;

class BrickExportAllocationEvidenceTest {
    @Test
    void sampleIsolatedJvmMemoryDuringConcurrentExports() throws Exception {
        if (Boolean.getBoolean("makerverse.measure.target")) {
            sampleTargetExport();
            return;
        }
        var format = BrickRevisionExportService.Format.valueOf(System.getProperty("makerverse.measure.format", "PDF"));
        var release = BrickCatalogueRelease.t10Candidate();
        var placements = new ArrayList<BrickPlacement>(2_000);
        for (int i = 0; i < 2_000; i++) {
            String id = String.format(Locale.ROOT, "%08x-0000-4000-8000-%012x", i + 1, i + 1L);
            placements.add(new BrickPlacement(id, "unit", "red", 0, 0, i, 0));
        }
        var saved = new BrickProjectPersistence.SavedBrickRevision(
                UUID.randomUUID(), "Memory candidate", 1, 1, UUID.randomUUID(), Instant.EPOCH,
                release.version(), release.releaseId(), HexFormat.of().formatHex(release.contentSha256()),
                new BrickDesign("candidate", placements, Map.of()));
        var memory = java.lang.management.ManagementFactory.getMemoryMXBean();
        var peakRss = new AtomicLong(-1);
        var peakHeap = new AtomicLong(-1);
        var peakNonHeap = new AtomicLong(-1);
        var peakCgroup = new AtomicLong(-1);
        var sampling = new java.util.concurrent.atomic.AtomicBoolean(true);
        var sampler = Thread.ofPlatform().daemon().start(() -> {
            while (sampling.get()) {
                peakRss.accumulateAndGet(linuxRssBytes(), Math::max);
                peakHeap.accumulateAndGet(memory.getHeapMemoryUsage().getUsed(), Math::max);
                peakNonHeap.accumulateAndGet(memory.getNonHeapMemoryUsage().getUsed(), Math::max);
                peakCgroup.accumulateAndGet(readLong(java.nio.file.Path.of("/sys/fs/cgroup/memory.current")), Math::max);
                try { Thread.sleep(10); }
                catch (InterruptedException stop) { Thread.currentThread().interrupt(); return; }
            }
        });
        var service = new BrickRevisionExportService((id, version) -> release);
        try (var callers = java.util.concurrent.Executors.newFixedThreadPool(2)) {
            var os = (com.sun.management.OperatingSystemMXBean) ManagementFactory.getOperatingSystemMXBean();
            long cpuStart = os.getProcessCpuTime();
            long sequentialStart = System.nanoTime();
            byte[] sequential = service.generate(saved, format).bytes();
            long sequentialElapsed = System.nanoTime() - sequentialStart;
            assertTrue(sequential.length > 0);
            var start = new java.util.concurrent.CountDownLatch(1);
            java.util.concurrent.Callable<byte[]> export = () -> {
                start.await();
                return service.generate(saved, format).bytes();
            };
            var a = callers.submit(export);
            var b = callers.submit(export);
            long concurrentStart = System.nanoTime();
            start.countDown();
            assertArrayEquals(sequential, a.get(60, java.util.concurrent.TimeUnit.SECONDS));
            assertArrayEquals(sequential, b.get(60, java.util.concurrent.TimeUnit.SECONDS));
            long concurrentElapsed = System.nanoTime() - concurrentStart;
            long cpuElapsed = os.getProcessCpuTime() - cpuStart;
            assertTrue(cpuStart >= 0 && cpuElapsed > 0, "Process CPU measurement required");
            String artifactHash = HexFormat.of().formatHex(java.security.MessageDigest.getInstance("SHA-256").digest(sequential));
            System.out.printf(Locale.ROOT, "Brick memory workload: format=%s sequentialBytes=%d sequentialMs=%.3f concurrentMs=%.3f cpuNs=%d artifactSha256=%s catalogueSha256=%s%n",
                    format, sequential.length, sequentialElapsed / 1_000_000.0, concurrentElapsed / 1_000_000.0,
                    cpuElapsed, artifactHash, HexFormat.of().formatHex(release.contentSha256()));
            if (Boolean.getBoolean("makerverse.measure.native")) reportNativeMemorySnapshot();
        } finally {
            sampling.set(false);
            sampler.interrupt();
            sampler.join();
            service.stop();
        }
        System.out.printf(Locale.ROOT,
                "Brick memory sample: format=%s pid=%d rssBytes=%d processHwmKiB=%s heapUsedBytes=%d nonHeapUsedBytes=%d cgroupCurrentBytes=%d cgroupLimitBytes=%d%n",
                format, ProcessHandle.current().pid(), peakRss.get(), readStatusKiB("VmHWM"), peakHeap.get(),
                peakNonHeap.get(), peakCgroup.get(), readLong(java.nio.file.Path.of("/sys/fs/cgroup/memory.max")));
    }

    /** Explicit opt-in for the isolated target collector. The ordinary test never writes exports. */
    private void sampleTargetExport() throws Exception {
        var format = BrickRevisionExportService.Format.valueOf(System.getProperty("makerverse.measure.format"));
        int concurrency = Integer.parseInt(System.getProperty("makerverse.measure.concurrency"));
        if (concurrency != 1 && concurrency != 2) throw new IllegalArgumentException("Invalid concurrency");
        var output = java.nio.file.Path.of(System.getProperty("makerverse.measure.output"));
        if (!output.isAbsolute() || !java.nio.file.Files.isDirectory(output.getParent()))
            throw new IllegalArgumentException("Absolute output path with existing parent required");
        var release = BrickCatalogueRelease.t10Candidate();
        var placements = new ArrayList<BrickPlacement>(2_000);
        for (int i = 0; i < 2_000; i++) {
            String id = String.format(Locale.ROOT, "%08x-0000-4000-8000-%012x", i + 1, i + 1L);
            placements.add(new BrickPlacement(id, "unit", "red", 0, 0, i, 0));
        }
        var saved = new BrickProjectPersistence.SavedBrickRevision(UUID.randomUUID(), "Memory candidate", 1, 1,
                UUID.randomUUID(), Instant.EPOCH, release.version(), release.releaseId(),
                HexFormat.of().formatHex(release.contentSha256()), new BrickDesign("candidate", placements, Map.of()));
        var memory = ManagementFactory.getMemoryMXBean();
        var rss = new AtomicLong(-1);
        var heap = new AtomicLong(-1);
        var nonheap = new AtomicLong(-1);
        var cgroup = new AtomicLong(-1);
        var sampling = new java.util.concurrent.atomic.AtomicBoolean(true);
        var sampler = Thread.ofPlatform().daemon().start(() -> {
            while (sampling.get()) {
                rss.accumulateAndGet(linuxRssBytes(), Math::max);
                heap.accumulateAndGet(memory.getHeapMemoryUsage().getUsed(), Math::max);
                nonheap.accumulateAndGet(memory.getNonHeapMemoryUsage().getUsed(), Math::max);
                cgroup.accumulateAndGet(readLong(java.nio.file.Path.of("/sys/fs/cgroup/memory.current")), Math::max);
                try { Thread.sleep(10); }
                catch (InterruptedException stop) { Thread.currentThread().interrupt(); return; }
            }
        });
        var service = new BrickRevisionExportService((id, version) -> release);
        byte[] artifact;
        long elapsed, cpu;
        try (var callers = java.util.concurrent.Executors.newFixedThreadPool(concurrency)) {
            var os = (com.sun.management.OperatingSystemMXBean) ManagementFactory.getOperatingSystemMXBean();
            var gate = new java.util.concurrent.CountDownLatch(1);
            var futures = new ArrayList<java.util.concurrent.Future<byte[]>>();
            for (int i = 0; i < concurrency; i++) futures.add(callers.submit(() -> {
                gate.await();
                return service.generate(saved, format).bytes();
            }));
            long cpuStart = os.getProcessCpuTime();
            long start = System.nanoTime();
            gate.countDown();
            artifact = futures.getFirst().get(60, java.util.concurrent.TimeUnit.SECONDS);
            for (var future : futures) assertArrayEquals(artifact, future.get(60, java.util.concurrent.TimeUnit.SECONDS));
            elapsed = System.nanoTime() - start;
            cpu = os.getProcessCpuTime() - cpuStart;
            assertTrue(artifact.length > 0 && cpu > 0);
        } finally {
            sampling.set(false);
            sampler.interrupt();
            sampler.join();
            service.stop();
        }
        long limit = readLong(java.nio.file.Path.of("/sys/fs/cgroup/memory.max"));
        assertTrue(rss.get() > 0 && heap.get() > 0 && nonheap.get() > 0 && cgroup.get() > 0 && limit > 0);
        java.nio.file.Files.write(output, artifact, java.nio.file.StandardOpenOption.CREATE_NEW);
        String artifactHash = HexFormat.of().formatHex(java.security.MessageDigest.getInstance("SHA-256").digest(artifact));
        String revisionHash = HexFormat.of().formatHex(java.security.MessageDigest.getInstance("SHA-256")
                .digest(placements.toString().getBytes(java.nio.charset.StandardCharsets.UTF_8)));
        System.out.printf(Locale.ROOT,
                "TargetExportSample {\"format\":\"%s\",\"concurrency\":%d,\"durationMs\":%.3f,\"cpuMs\":%.3f,\"jvmRssBytes\":%d,\"heapBytes\":%d,\"nonHeapBytes\":%d,\"containerLimitBytes\":%d,\"containerPeakBytes\":%d,\"cgroupPeakBytes\":%d,\"artifactBytes\":%d,\"artifactSha256\":\"%s\",\"revisionFingerprint\":\"%s\",\"catalogueFingerprint\":\"%s\"}%n",
                format, concurrency, elapsed / 1_000_000.0, cpu / 1_000_000.0, rss.get(), heap.get(), nonheap.get(),
                limit, cgroup.get(), cgroup.get(), artifact.length, artifactHash, revisionHash,
                HexFormat.of().formatHex(release.contentSha256()));
    }

    private static void reportNativeMemorySnapshot() {
        var jcmd = java.nio.file.Path.of(System.getProperty("java.home"), "bin",
                System.getProperty("os.name").startsWith("Windows") ? "jcmd.exe" : "jcmd");
        java.nio.file.Path output = null;
        try {
            output = java.nio.file.Files.createTempFile("brick-native-memory-", ".txt");
            var process = new ProcessBuilder(jcmd.toString(), Long.toString(ProcessHandle.current().pid()),
                    "VM.native_memory", "summary", "scale=KB").redirectErrorStream(true)
                    .redirectOutput(output.toFile()).start();
            if (!process.waitFor(10, java.util.concurrent.TimeUnit.SECONDS)) {
                process.destroyForcibly();
                System.out.println("Brick native memory snapshot: unavailable (jcmd timeout)");
                return;
            }
            try (var lines = java.nio.file.Files.lines(output)) {
                System.out.println("Brick native memory snapshot: " + lines
                        .map(String::trim).filter(line -> line.startsWith("Total: reserved="))
                        .findFirst().orElse("unavailable"));
            }
        } catch (java.io.IOException | InterruptedException unavailable) {
            if (unavailable instanceof InterruptedException) Thread.currentThread().interrupt();
            System.out.println("Brick native memory snapshot: unavailable");
        } finally {
            if (output != null) {
                try { java.nio.file.Files.deleteIfExists(output); }
                catch (java.io.IOException cleanup) { System.out.println("Brick native memory snapshot cleanup failed"); }
            }
        }
    }

    private static long linuxRssBytes() {
        long kib = readStatusKiB("VmRSS");
        return kib < 0 ? -1 : kib * 1024;
    }

    private static long readStatusKiB(String field) {
        try (var lines = java.nio.file.Files.lines(java.nio.file.Path.of("/proc/self/status"))) {
            return lines.filter(line -> line.startsWith(field + ":"))
                    .map(line -> line.substring(field.length() + 1).trim().split("\\s+")[0])
                    .mapToLong(Long::parseLong).findFirst().orElse(-1);
        } catch (java.io.IOException | RuntimeException unavailable) { return -1; }
    }

    private static long readLong(java.nio.file.Path path) {
        try { return Long.parseLong(java.nio.file.Files.readString(path).trim()); }
        catch (java.io.IOException | RuntimeException unavailable) { return -1; }
    }

    @Test
    void exactArtifactByteLimitAcceptsAndOneByteLessRejects() {
        var release = BrickCatalogueRelease.t10Candidate();
        var saved = new BrickProjectPersistence.SavedBrickRevision(
                UUID.randomUUID(), "Boundary", 1, 1, UUID.randomUUID(), Instant.EPOCH,
                release.version(), release.releaseId(), HexFormat.of().formatHex(release.contentSha256()),
                new BrickDesign("boundary", java.util.List.of(new BrickPlacement("a", "unit", "red", 0, 0, 0, 0)), Map.of()));
        for (var format : BrickRevisionExportService.Format.values()) {
            var baseline = new BrickRevisionExportService((id, version) -> release);
            int size;
            byte[] expected;
            try {
                expected = baseline.generate(saved, format).bytes();
                size = expected.length;
            } finally { baseline.stop(); }
            var exact = new BrickRevisionExportService((id, version) -> release, size, 30, 1);
            var shortLimit = new BrickRevisionExportService((id, version) -> release, size - 1, 30, 1);
            try {
                assertArrayEquals(expected, exact.generate(saved, format).bytes());
                assertThrows(BrickExportTooLargeException.class, () -> shortLimit.generate(saved, format));
            } finally { exact.stop(); shortLimit.stop(); }
        }
    }

    @Test
    void placementCandidateBoundaryIsEnforcedBeforeParsingPlacements() {
        var placements = new ArrayList<BrickCalculationController.PlacementInput>();
        for (int i = 0; i < 2_000; i++) {
            String id = String.format(Locale.ROOT, "%08x-0000-4000-8000-%012x", i + 1, i + 1L);
            placements.add(new BrickCalculationController.PlacementInput(id, "unit", "red", 0, 0, i, "0"));
        }
        var accepted = new BrickCalculationController.CalculationRequest(
                new BrickCalculationController.Configuration("BRICK", 1, null, placements, java.util.List.of()));
        assertEquals(2_000, BrickCalculationController.parse(accepted).placements().size());
        placements.add(null);
        var error = assertThrows(com.makerverse.brick.BrickInputException.class,
                () -> BrickCalculationController.parse(accepted));
        assertEquals("PLACEMENT_LIMIT_EXCEEDED", error.code());
        assertEquals("/configuration/placements", error.pointer());
    }

    @Test
    void measureTwoConcurrentCandidateExports() throws Exception {
        var release = BrickCatalogueRelease.t10Candidate();
        var placements = new ArrayList<BrickPlacement>(2_000);
        for (int i = 0; i < 2_000; i++) {
            String id = String.format(Locale.ROOT, "%08x-0000-4000-8000-%012x", i + 1, i + 1L);
            placements.add(new BrickPlacement(id, "unit", "red", 0, 0, i, 0));
        }
        var saved = new BrickProjectPersistence.SavedBrickRevision(
                UUID.randomUUID(), "Local candidate", 1, 1, UUID.randomUUID(), Instant.EPOCH,
                release.version(), release.releaseId(), HexFormat.of().formatHex(release.contentSha256()),
                new BrickDesign("candidate", placements, Map.of()));
        var service = new BrickRevisionExportService((id, version) -> release);
        try (var callers = java.util.concurrent.Executors.newFixedThreadPool(2)) {
            for (var format : BrickRevisionExportService.Format.values()) {
                var start = new java.util.concurrent.CountDownLatch(1);
                java.util.concurrent.Callable<long[]> request = () -> {
                    start.await();
                    long started = System.nanoTime();
                    var artifact = service.generate(saved, format);
                    return new long[]{System.nanoTime() - started, artifact.bytes().length};
                };
                var first = callers.submit(request);
                var second = callers.submit(request);
                long started = System.nanoTime();
                start.countDown();
                long[] a = first.get(60, java.util.concurrent.TimeUnit.SECONDS);
                long[] b = second.get(60, java.util.concurrent.TimeUnit.SECONDS);
                assertEquals(a[1], b[1]);
                assertTrue(a[1] > 0 && a[1] <= BrickRevisionExportService.MAX_ARTIFACT_BYTES);
                System.out.printf(Locale.ROOT,
                        "Brick concurrent latency: format=%s placements=2000 callers=2 bytes=%d firstMs=%.3f secondMs=%.3f wallMs=%.3f%n",
                        format, a[1], a[0] / 1_000_000.0, b[0] / 1_000_000.0,
                        (System.nanoTime() - started) / 1_000_000.0);
            }
        } finally { service.stop(); }
    }

    @Test
    void measureLocalWorkerAllocationForEachCandidateFormat() {
        var bean = ManagementFactory.getPlatformMXBean(com.sun.management.ThreadMXBean.class);
        boolean supported = bean != null && bean.isThreadAllocatedMemorySupported();
        if (supported && !bean.isThreadAllocatedMemoryEnabled()) bean.setThreadAllocatedMemoryEnabled(true);
        var release = BrickCatalogueRelease.t10Candidate();
        var placements = new ArrayList<BrickPlacement>(2_000);
        for (int i = 0; i < 2_000; i++) {
            String id = String.format(Locale.ROOT, "%08x-0000-4000-8000-%012x", i + 1, i + 1L);
            placements.add(new BrickPlacement(id, "unit", "red", 0, 0, i, 0));
        }
        var saved = new BrickProjectPersistence.SavedBrickRevision(
                UUID.randomUUID(), "Local candidate", 1, 1, UUID.randomUUID(),
                Instant.EPOCH, release.version(), release.releaseId(),
                HexFormat.of().formatHex(release.contentSha256()), new BrickDesign("candidate", placements, Map.of()));
        var threadId = new AtomicLong();
        var allocationStart = new AtomicLong(-1);
        var service = new BrickRevisionExportService((id, version) -> {
            long worker = Thread.currentThread().threadId();
            threadId.set(worker);
            allocationStart.set(supported ? bean.getThreadAllocatedBytes(worker) : -1);
            return release;
        });
        try {
            for (var format : BrickRevisionExportService.Format.values()) {
                long[] elapsed = new long[3];
                for (int run = 0; run < elapsed.length; run++) {
                    long start = System.nanoTime();
                    var artifact = service.generate(saved, format);
                    elapsed[run] = System.nanoTime() - start;
                    long end = supported ? bean.getThreadAllocatedBytes(threadId.get()) : -1;
                    long before = allocationStart.get();
                    assertTrue(artifact.bytes().length > 0);
                    assertTrue(artifact.bytes().length <= BrickRevisionExportService.MAX_ARTIFACT_BYTES);
                    if (supported) assertTrue(before >= 0 && end >= before, "worker allocation counter must be available");
                    System.out.printf(Locale.ROOT,
                            "Brick local allocation: format=%s run=%d placements=2000 bytes=%d elapsedMs=%.3f workerAllocatedBytes=%s%n",
                            format, run + 1, artifact.bytes().length, elapsed[run] / 1_000_000.0,
                            supported ? Long.toString(end - before) : "unavailable");
                }
                java.util.Arrays.sort(elapsed);
                System.out.printf(Locale.ROOT,
                        "Brick local latency: format=%s samples=3 minMs=%.3f medianMs=%.3f maxMs=%.3f%n",
                        format, elapsed[0] / 1_000_000.0, elapsed[1] / 1_000_000.0, elapsed[2] / 1_000_000.0);
            }
        } finally { service.stop(); }
    }
}
