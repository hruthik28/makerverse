package com.makerverse.feasibility.book;

import java.lang.management.ManagementFactory;
import java.lang.management.ThreadMXBean;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.function.Supplier;

/** Reproducible, non-production batched probe benchmark; results are descriptive, not capacity limits. */
public final class BookBenchmarkCli {
    private static final int WARMUP_BATCHES = 5;
    private static final int MEASURED_BATCHES = 10;
    private static final int OPERATIONS_PER_BATCH = 200;

    private BookBenchmarkCli() { }

    public static void main(String[] args) throws Exception {
        if (args.length != 1) throw new IllegalArgumentException("usage: BookBenchmarkCli output.csv");
        Path out = Path.of(args[0]);
        Files.createDirectories(out.getParent());
        List<String> rows = new ArrayList<>();
        rows.add(header());
        BookImposition generator = new BookImposition();
        for (BindingStyle style : BindingStyle.values()) for (int pages : new int[]{8, 32, 64}) {
            BookInput input = new BookInput("bench-" + style + "-" + pages, style, pages, 16, 148, 210, 297, 210);
            Supplier<BookResult> operation = () -> generator.generate(input);
            for (int i = 0; i < WARMUP_BATCHES; i++) runBatch(operation, OPERATIONS_PER_BATCH);
            for (int i = 0; i < MEASURED_BATCHES; i++) {
                Sample sample = runBatch(operation, OPERATIONS_PER_BATCH);
                rows.add(sample.row(style + "-" + pages, i));
            }
        }
        Files.write(out, rows);
    }

    private static String header() {
        return "workload,iteration,batch_operations,elapsed_ns,avg_latency_ns,throughput_ops_per_sec,thread_cpu_ns,heap_used_before_bytes,heap_used_after_bytes,heap_peak_observed_bytes";
    }

    private static Sample runBatch(Supplier<BookResult> operation, int operations) {
        long heapBefore = usedHeap(), cpuBefore = cpuTime(), start = System.nanoTime(), observedPeak = heapBefore;
        for (int i = 0; i < operations; i++) {
            BookResult result = operation.get();
            if (!result.pageMultiplicityValid() || result.sheets().isEmpty()) throw new IllegalStateException("invalid benchmark output");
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
