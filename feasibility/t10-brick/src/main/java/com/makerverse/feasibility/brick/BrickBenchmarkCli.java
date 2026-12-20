package com.makerverse.feasibility.brick;

import java.lang.management.ManagementFactory;
import java.lang.management.ThreadMXBean;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.function.Supplier;

/** Synthetic connected-chain batched workload; it is not a production capacity benchmark. */
public final class BrickBenchmarkCli {
    private static final int WARMUP_BATCHES = 5;
    private static final int MEASURED_BATCHES = 10;

    private BrickBenchmarkCli() { }

    public static void main(String[] args) throws Exception {
        if (args.length != 1) throw new IllegalArgumentException("usage: BrickBenchmarkCli output.csv");
        Path out = Path.of(args[0]);
        Files.createDirectories(out.getParent());
        List<String> rows = new ArrayList<>();
        rows.add(header());
        BrickAnalyzer analyzer = new BrickAnalyzer();
        BrickPart unit = new BrickPart("unit", 1, 1, 1, Set.of("red"), Set.of(0, 90, 180, 270), "generic");
        for (int count : new int[]{10, 50, 100, 250, 500}) {
            List<BrickPlacement> placements = new ArrayList<>();
            for (int i = 0; i < count; i++) placements.add(new BrickPlacement("p" + i, "unit", "red", i, 0, 0, 0, i / 50 + 1));
            BrickInput input = new BrickInput("bench-chain-" + count, List.of(unit), placements,
                    Map.of(new PartColor("unit", "red"), InventoryValue.known(count)));
            int operations = operationsFor(count);
            Supplier<BrickResult> operation = () -> analyzer.analyze(input);
            for (int i = 0; i < WARMUP_BATCHES; i++) runBatch(operation, operations, count);
            for (int i = 0; i < MEASURED_BATCHES; i++) {
                Sample sample = runBatch(operation, operations, count);
                rows.add(sample.row(count + "-placements", i));
            }
        }
        Files.write(out, rows);
    }

    private static int operationsFor(int count) {
        if (count <= 10) return 500;
        if (count <= 50) return 100;
        if (count <= 100) return 50;
        if (count <= 250) return 10;
        return 3;
    }

    private static String header() {
        return "workload,iteration,batch_operations,elapsed_ns,avg_latency_ns,throughput_ops_per_sec,thread_cpu_ns,heap_used_before_bytes,heap_used_after_bytes,heap_peak_observed_bytes";
    }

    private static Sample runBatch(Supplier<BrickResult> operation, int operations, int expectedParts) {
        long heapBefore = usedHeap(), cpuBefore = cpuTime(), start = System.nanoTime(), observedPeak = heapBefore;
        for (int i = 0; i < operations; i++) {
            BrickResult result = operation.get();
            if (!result.valid() || result.bom().get(new PartColor("unit", "red")) != expectedParts)
                throw new IllegalStateException("invalid benchmark output");
            observedPeak = Math.max(observedPeak, usedHeap());
        }
        long elapsed = System.nanoTime() - start, cpuAfter = cpuTime(), heapAfter = usedHeap();
        long cpu = cpuBefore < 0 || cpuAfter < 0 ? -1 : Math.max(0, cpuAfter - cpuBefore);
        return new Sample(operations, elapsed, cpu, heapBefore, heapAfter, Math.max(observedPeak, heapAfter));
    }

    private static long usedHeap() { Runtime r = Runtime.getRuntime(); return r.totalMemory() - r.freeMemory(); }
    private static long cpuTime() {
        ThreadMXBean bean = ManagementFactory.getThreadMXBean();
        return bean.isCurrentThreadCpuTimeSupported() ? bean.getCurrentThreadCpuTime() : -1;
    }

    private record Sample(int operations, long elapsed, long cpu, long heapBefore, long heapAfter, long heapPeakObserved) {
        private String row(String workload, int iteration) {
            double average = (double) elapsed / operations;
            double throughput = (double) operations * 1_000_000_000d / elapsed;
            return String.format(Locale.ROOT, "%s,%d,%d,%d,%.3f,%.3f,%d,%d,%d,%d",
                    workload, iteration, operations, elapsed, average, throughput, cpu,
                    heapBefore, heapAfter, heapPeakObserved);
        }
    }
}
