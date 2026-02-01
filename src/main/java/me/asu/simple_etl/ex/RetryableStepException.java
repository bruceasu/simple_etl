package me.asu.simple_etl.ex;

public class RetryableStepException extends RuntimeException {
    public RetryableStepException(String msg, Throwable cause) { super(msg, cause); }
    public RetryableStepException(String msg) { super(msg); }
}