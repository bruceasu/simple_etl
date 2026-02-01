package me.asu.simple_etl.ex;

import java.sql.SQLException;
import java.util.Set;

public class FailureClassifier {

    // 典型可重试 SQLSTATE（Postgres 常见）
    // 40001: serialization_failure
    // 40P01: deadlock_detected
    // 08000/08006: connection_exception
    private static final Set<String> RETRYABLE_SQLSTATE =
            Set.of("40001","40P01","08000","08006","08001","08003","08004","08007");

    public static boolean isRetryable(Throwable e) {
        Throwable t = unwrap(e);

        if (t instanceof NonRetryableStepException) return false;
        if (t instanceof RetryableStepException) return true;

        // SQL
        SQLException se = findSqlException(t);
        if (se != null) {
            String state = se.getSQLState();
            if (state != null && RETRYABLE_SQLSTATE.contains(state)) return true;
            // 语法/权限/表不存在等：一般不可重试
            return false;
        }

        // 网络常见（按需补）
        String msg = String.valueOf(t.getMessage()).toLowerCase();
        if (msg.contains("timeout") || msg.contains("timed out") || msg.contains("connection reset")) {
            return true;
        }

        // 默认：不可重试（保守）
        return false;
    }

    private static Throwable unwrap(Throwable e) {
        Throwable t = e;
        while (t.getCause() != null && (t instanceof RuntimeException)) t = t.getCause();
        return t;
    }

    private static SQLException findSqlException(Throwable t) {
        while (t != null) {
            if (t instanceof SQLException se) return se;
            t = t.getCause();
        }
        return null;
    }
}