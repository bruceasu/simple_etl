package me.asu.uitl;

import me.asu.simple_etl.ex.FailureClassifier;

import java.time.Duration;
import java.util.concurrent.Callable;

public class Retry {

    public static <T> T runWithReturn(
            Callable<T> fn,
            int maxRetries,
            Duration initialBackoff,
            Duration maxBackoff
    ) {
        long backoffMs = initialBackoff.toMillis();
        int attempt = 0;
        while (true) {
            try {
                return fn.call();
            } catch (Exception e) {
                boolean retryable = FailureClassifier.isRetryable(e);
                attempt++;
                if (!retryable || attempt > maxRetries) {
                    throw (e instanceof RuntimeException re) ? re : new RuntimeException(e);
                }
                try {
                    Thread.sleep(backoffMs);
                } catch (InterruptedException ie) {
                    Thread.currentThread().interrupt();
                    throw new RuntimeException("Interrupted during retry backoff", ie);
                }
                backoffMs = Math.min(backoffMs * 2, maxBackoff.toMillis());
            }
        }
    }

    public static void runWithoutReturn(
            Runnable fn,
            int maxRetries,
            Duration initialBackoff,
            Duration maxBackoff
    ) {
        runWithReturn(() -> { fn.run(); return null; }, maxRetries, initialBackoff, maxBackoff);
    }
}