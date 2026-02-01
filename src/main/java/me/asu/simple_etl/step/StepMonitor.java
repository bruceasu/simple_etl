package me.asu.simple_etl.step;

import java.time.Duration;
import java.util.Map;

public interface StepMonitor {
    void stepStart(String job, String step, Map<String,Object> tags);
    void stepSuccess(String job, String step, Duration elapsed, long rowCount, Map<String,Object> tags);
    void stepFailure(String job, String step, Duration elapsed, Throwable error, boolean retryable, Map<String,Object> tags);
    void stepWarn(String job, String step, String kind, Duration elapsed, Map<String,Object> tags);
}