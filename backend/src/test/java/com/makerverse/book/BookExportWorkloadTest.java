package com.makerverse.book;

import org.junit.jupiter.api.Test;

import java.lang.management.ManagementFactory;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertTrue;

/** Local synthetic workload evaluation. Results do not establish production capacity. */
class BookExportWorkloadTest {
    @Test
    void evaluateSupportedDigitalTuplesAndDimensionBoundaries() {
        long maxPdf = 0, maxZip = 0, maxNanos = 0, maxAllocated = 0;
        var platformBean = ManagementFactory.getThreadMXBean();
        com.sun.management.ThreadMXBean allocationBean = platformBean instanceof com.sun.management.ThreadMXBean bean
                && bean.isThreadAllocatedMemorySupported() && bean.isThreadAllocatedMemoryEnabled() ? bean : null;
        long threadId = Thread.currentThread().threadId();
        int cases = 0;
        UUID project = UUID.fromString("12345678-1234-1234-1234-123456789abc");
        for (BookBinding binding : BookBinding.values()) {
            for (int pages = 8; pages <= 64; pages += 4) {
                for (int capacity = 8; capacity <= 64; capacity += 4) {
                    var config = BookConfiguration.parse(binding, pages, capacity,
                            "599.99", "1199.99", "1200", "1200", "1.99");
                    var design = new BookDesignDeriver().derive(config);
                    long allocated = allocationBean == null ? 0 : allocationBean.getThreadAllocatedBytes(threadId);
                    long start = System.nanoTime();
                    int pdf = BookPrintExporter.pdf(config, design).length;
                    int zip = BookPrintExporter.svgZip(config, design, project, 1).length;
                    maxNanos = Math.max(maxNanos, System.nanoTime() - start);
                    if (allocationBean != null) {
                        maxAllocated = Math.max(maxAllocated, allocationBean.getThreadAllocatedBytes(threadId) - allocated);
                    }
                    maxPdf = Math.max(maxPdf, pdf);
                    maxZip = Math.max(maxZip, zip);
                    cases++;
                }
            }
            var smallest = BookConfiguration.parse(binding, 8, 8, "1", "1", "2", "1", "0.01");
            var design = new BookDesignDeriver().derive(smallest);
            assertTrue(BookPrintExporter.pdf(smallest, design).length > 0);
            assertTrue(BookPrintExporter.svgZip(smallest, design, project, 1).length > 0);
        }
        assertTrue(maxPdf < 8L * 1024 * 1024);
        assertTrue(maxZip < 8L * 1024 * 1024);
        System.out.printf("Book export synthetic cases=%d maxPdfBytes=%d maxZipBytes=%d maxCombinedNanos=%d maxThreadAllocatedBytes=%d%n",
                cases, maxPdf, maxZip, maxNanos, maxAllocated);
    }
}
