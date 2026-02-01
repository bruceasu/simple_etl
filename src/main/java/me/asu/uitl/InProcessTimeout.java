package me.asu.uitl;

import java.time.Duration;
import java.util.concurrent.*;

public class InProcessTimeout {

    public static <T> T run(Callable<T> task, Duration timeout) {
        ExecutorService es = Executors.newSingleThreadExecutor(r -> {
            Thread t = new Thread(r, "script-runner");
            t.setDaemon(true);
            return t;
        });
        Future<T> f = es.submit(task);
        try {
            return f.get(timeout.toMillis(), TimeUnit.MILLISECONDS);
        } catch (TimeoutException te) {
            f.cancel(true); // 仅中断
            throw new RuntimeException("Script timeout: " + timeout, te);
        } catch (Exception e) {
            throw new RuntimeException("Script failed", e);
        } finally {
            es.shutdownNow();
        }
    }
}