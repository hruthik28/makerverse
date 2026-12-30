package com.makerverse.platform.exports;

import java.io.IOException;
import java.math.BigInteger;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Optional;

/** Linux process RSS and cgroup v2 limit, when both are observable. */
final class ExportMemoryBudget {
    record Sample(long rssBytes, long limitBytes, long processHighWaterBytes, long cgroupCurrentBytes) {
        Sample(long rssBytes, long limitBytes) { this(rssBytes, limitBytes, rssBytes, rssBytes); }
        boolean belowThreshold() {
            // VmHWM is process-lifetime high water. Using it is conservative across exports
            // and catches peaks between samples. A pressured process needs a restart to recover.
            return rssBytes >= 0 && processHighWaterBytes >= 0 && limitBytes > 0
                    && BigInteger.valueOf(Math.max(rssBytes, processHighWaterBytes))
                    .multiply(BigInteger.TEN).compareTo(BigInteger.valueOf(limitBytes)
                            .multiply(BigInteger.valueOf(7))) < 0;
        }
    }

    static Optional<Sample> observe() {
        try {
            var status = Files.readAllLines(Path.of("/proc/self/status"));
            long bytes = statusBytes(status, "VmRSS:");
            long highWater = statusBytes(status, "VmHWM:");
            var group = Files.readAllLines(Path.of("/proc/self/cgroup")).stream()
                    .filter(line -> line.startsWith("0::")).findFirst().orElseThrow().substring(3);
            Path root = Path.of("/sys/fs/cgroup").toAbsolutePath().normalize();
            Path directory = root.resolve(group.startsWith("/") ? group.substring(1) : group).normalize();
            if (!directory.startsWith(root)) return Optional.empty();
            long maximum = Long.MAX_VALUE;
            for (Path current = directory; current != null && current.startsWith(root); current = current.getParent()) {
                String limit = Files.readString(current.resolve("memory.max")).trim();
                if (!limit.equals("max")) maximum = Math.min(maximum, Long.parseLong(limit));
                if (current.equals(root)) break;
            }
            if (maximum == Long.MAX_VALUE) return Optional.empty();
            long current = Long.parseLong(Files.readString(directory.resolve("memory.current")).trim());
            return maximum > 0 && bytes >= 0 && highWater >= 0 && current >= 0
                    ? Optional.of(new Sample(bytes, maximum, highWater, current)) : Optional.empty();
        } catch (IOException | RuntimeException unavailable) {
            return Optional.empty();
        }
    }

    private static long statusBytes(java.util.List<String> status, String field) {
        var parts = status.stream().filter(line -> line.startsWith(field))
                .findFirst().orElseThrow().trim().split("\\s+");
        if (parts.length != 3 || !parts[2].equals("kB")) throw new IllegalArgumentException();
        return Math.multiplyExact(Long.parseLong(parts[1]), 1024);
    }
}
