package com.makerverse.platform.exports;

import java.time.Duration;
import java.util.concurrent.Callable;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

/** Disposable HTTP export boundary. No worker is replaced while it is still executing. */
public final class DisposableExports {
    private static final ExportWorkerPool WORKERS = new ExportWorkerPool(ExportMemoryBudget::observe);
    static {
        Runtime.getRuntime().addShutdownHook(new Thread(() -> WORKERS.close(Duration.ofSeconds(2)),
                "makerverse-export-shutdown"));
    }
    private DisposableExports() { }

    public static <T> T run(Callable<T> task) {
        return WORKERS.execute(task, Duration.ofSeconds(30));
    }

    public static byte[] bounded(byte[] bytes, int maximum) {
        if (bytes.length == 0 || bytes.length > maximum)
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE, "Export size exceeded");
        return bytes;
    }
}
