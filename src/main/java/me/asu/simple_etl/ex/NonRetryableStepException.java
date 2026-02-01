package me.asu.simple_etl.ex;

public class NonRetryableStepException extends RuntimeException {
    public NonRetryableStepException(String msg, Throwable cause) { super(msg, cause); }
    public NonRetryableStepException(String msg) { super(msg); }
}