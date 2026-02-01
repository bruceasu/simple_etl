package me.asu.simple_etl.step;

import java.time.Duration;

public record StepOptions(
        Isolation isolation,
        Duration timeout,        // hard limit (optional)
        Duration softTimeout,    // warn only
        Duration sla,            // SLO/SLA threshold for alerting
        int maxRetries,
        Duration backoff
) {
    public static final StepOptions DEFAULT =
            new StepOptions(Isolation.DEFAULT,
                    Duration.ofMinutes(30),
                    Duration.ofMinutes(10),
                    Duration.ofMinutes(5),
                    0, Duration.ZERO);

    public enum Isolation {
        DEFAULT,
        READ_COMMITTED,
        REPEATABLE_READ,
        SERIALIZABLE
    }
}