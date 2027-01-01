package com.makerverse.platform.exports;

import java.time.Duration;
import java.util.Optional;
import java.util.concurrent.*;
import org.junit.jupiter.api.Test;
import org.springframework.web.server.ResponseStatusException;

import static org.junit.jupiter.api.Assertions.*;

class ExportWorkerPoolTest {
    private final ExportMemoryBudget.Sample healthy = new ExportMemoryBudget.Sample(10, 100);

    @Test void rejectsUnboundedDeadlinesBeforeAdmission() {
        var pool = new ExportWorkerPool(() -> Optional.of(healthy));
        try {
            for (var deadline : new Duration[]{null, Duration.ZERO, Duration.ofSeconds(-1), Duration.ofSeconds(31)})
                assertThrows(IllegalArgumentException.class, () -> pool.execute(() -> 1, deadline));
            assertEquals(0, pool.activeWorkers());
        } finally { pool.close(Duration.ofSeconds(2)); }
    }

    @Test void pressureCancelsActiveWorkAndCapacityRecovers() throws Exception {
        var memory = new java.util.concurrent.atomic.AtomicReference<>(Optional.of(healthy));
        var pool = new ExportWorkerPool(memory::get);
        var entered = new CountDownLatch(1);
        try (var caller = Executors.newSingleThreadExecutor()) {
            try {
                var result = caller.submit(() -> assertThrows(ResponseStatusException.class, () -> pool.execute(() -> {
                    entered.countDown(); Thread.sleep(10_000); return 1;
                }, Duration.ofSeconds(5))));
                assertTrue(entered.await(2, TimeUnit.SECONDS));
                memory.set(Optional.empty());
                result.get(3, TimeUnit.SECONDS);
                for (int i = 0; i < 100 && pool.activeWorkers() != 0; i++) Thread.sleep(10);
                assertEquals(0, pool.activeWorkers());
                memory.set(Optional.of(healthy));
                assertEquals(2, pool.execute(() -> 2, Duration.ofSeconds(1)));
            } finally { pool.close(Duration.ofSeconds(2)); }
        }
    }

    @Test void rejectsUnavailableOrPressuredMemory() {
        for (var sample : java.util.List.of(Optional.<ExportMemoryBudget.Sample>empty(),
                Optional.of(new ExportMemoryBudget.Sample(70, 100)))) {
            var pool = new ExportWorkerPool(() -> sample);
            try { assertThrows(ResponseStatusException.class, () -> pool.execute(() -> 1, Duration.ofSeconds(1))); }
            finally { assertTrue(pool.close(Duration.ofSeconds(2))); }
        }
    }

    @Test void cancellationRetainsCapacityUntilWorkerActuallyExits() throws Exception {
        var pool = new ExportWorkerPool(() -> Optional.of(healthy));
        var entered = new CountDownLatch(2);
        var release = new CountDownLatch(1);
        try (var callers = Executors.newFixedThreadPool(2)) {
            Callable<Integer> uncooperative = () -> {
                entered.countDown();
                boolean done = false;
                while (!done) {
                    try { release.await(); done = true; }
                    catch (InterruptedException ignored) { /* deliberately model an uncooperative task */ }
                }
                return 1;
            };
            try {
                var first = callers.submit(() -> assertThrows(ResponseStatusException.class,
                        () -> pool.execute(uncooperative, Duration.ofMillis(300))));
                var second = callers.submit(() -> assertThrows(ResponseStatusException.class,
                        () -> pool.execute(uncooperative, Duration.ofMillis(300))));
                assertTrue(entered.await(2, TimeUnit.SECONDS));
                first.get(3, TimeUnit.SECONDS); second.get(3, TimeUnit.SECONDS);
                assertEquals(2, pool.activeWorkers());
                assertThrows(ResponseStatusException.class, () -> pool.execute(() -> 2, Duration.ofSeconds(1)));
                release.countDown();
                for (int i = 0; i < 100 && pool.activeWorkers() != 0; i++) Thread.sleep(10);
                assertEquals(0, pool.activeWorkers());
            } finally { release.countDown(); pool.close(Duration.ofSeconds(2)); }
        }
    }

    @Test void shutdownCancelsCallersAndRejectsNewWork() throws Exception {
        var pool = new ExportWorkerPool(() -> Optional.of(healthy));
        var entered = new CountDownLatch(1);
        try (var caller = Executors.newSingleThreadExecutor()) {
            var result = caller.submit(() -> assertThrows(ResponseStatusException.class, () -> pool.execute(() -> {
                entered.countDown(); Thread.sleep(10_000); return 1;
            }, Duration.ofSeconds(20))));
            assertTrue(entered.await(2, TimeUnit.SECONDS));
            assertTrue(pool.close(Duration.ofSeconds(2)));
            result.get(2, TimeUnit.SECONDS);
            assertThrows(ResponseStatusException.class, () -> pool.execute(() -> 1, Duration.ofSeconds(1)));
        } finally { pool.close(Duration.ofSeconds(2)); }
    }
}
