package me.asu.simple_etl.step;

import com.fasterxml.jackson.databind.ObjectMapper;

import java.time.Duration;
import java.time.Instant;
import java.util.*;

public class EmfStepMonitor implements StepMonitor {

    private static final ObjectMapper om = new ObjectMapper();
    private final String namespace;
    private final String service;

    public EmfStepMonitor(String namespace, String service) {
        this.namespace = namespace;
        this.service = service;
    }

    @Override
    public void stepStart(String job, String step, Map<String,Object> tags) {
        // 可选：一般不必发 start
    }

    @Override
    public void stepSuccess(String job, String step, Duration elapsed, long rowCount, Map<String,Object> tags) {
        emit(job, step, elapsed, rowCount, "OK", null, false, tags);
    }

    @Override
    public void stepFailure(String job, String step,  Duration elapsed, Throwable error, boolean retryable, Map<String,Object> tags) {
        emit(job, step,  elapsed, 0, "FAILED", truncate(error), retryable, tags);
    }

    @Override
    public void stepWarn(String job, String step, String kind, Duration elapsed, Map<String,Object> tags) {
        // kind: SOFT_TIMEOUT / SLA_BREACH
        Map<String,Object> extra = new HashMap<>();
        extra.put("warn_kind", kind);
        emit(job, step, elapsed, 0, "WARN", null, false, merge(tags, extra));
    }

    private void emit(String job, String step,  Duration elapsed, long rowCount,
                      String status, String error, boolean retryable, Map<String,Object> tags) {
        try {
            Map<String,Object> m = new LinkedHashMap<>();
            m.put("_aws", Map.of(
                    "Timestamp", Instant.now().toEpochMilli(),
                    "CloudWatchMetrics", List.of(Map.of(
                            "Namespace", namespace,
                            "Dimensions", List.of(List.of("Service","Job","Step","DataSource","Status")),
                            "Metrics", List.of(
                                    Map.of("Name","StepElapsedMs","Unit","Milliseconds"),
                                    Map.of("Name","StepRows","Unit","Count"),
                                    Map.of("Name","StepFailures","Unit","Count"),
                                    Map.of("Name","StepRetryableFailures","Unit","Count"),
                                    Map.of("Name","StepWarnings","Unit","Count")
                            )
                    ))
            ));

            m.put("Service", service);
            m.put("Job", job);
            m.put("Step", step);
            m.put("Status", status);

            m.put("StepElapsedMs", elapsed.toMillis());
            m.put("StepRows", rowCount);

            m.put("StepFailures", "FAILED".equals(status) ? 1 : 0);
            m.put("StepRetryableFailures", ("FAILED".equals(status) && retryable) ? 1 : 0);
            m.put("StepWarnings", "WARN".equals(status) ? 1 : 0);

            if (error != null) m.put("Error", error);
            if (tags != null) m.putAll(tags);

            System.out.println(om.writeValueAsString(m));
        } catch (Exception ignore) {
            // 不要因为监控影响主流程
        }
    }

    private static String truncate(Throwable e) {
        String s = e.getClass().getSimpleName() + ": " + String.valueOf(e.getMessage());
        return s.length() > 1500 ? s.substring(0, 1500) : s;
    }

    private static Map<String,Object> merge(Map<String,Object> a, Map<String,Object> b) {
        Map<String,Object> m = new HashMap<>();
        if (a != null) m.putAll(a);
        if (b != null) m.putAll(b);
        return m;
    }
}