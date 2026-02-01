package me.asu.simple_etl.log;

import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;

import java.time.Instant;
import java.util.HashMap;
import java.util.Map;

@Repository
public class RunLogRepository {

    private final NamedParameterJdbcTemplate jdbc;

    public RunLogRepository(
            @Qualifier("bizJdbc") NamedParameterJdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    public void log(String runnerId, String jobName, java.time.LocalDate day,
                    String stage, Integer shard,
                    Instant start, Instant end,
                    Long rows, String status, String err) {

        long ms = java.time.Duration.between(start, end).toMillis();
        Map<String, Object> params = new HashMap<>();
        params.put("r", runnerId);
        params.put("n", jobName);
        params.put("d", day);
        params.put("s", stage);
        params.put("sh", shard);
        params.put("st", java.sql.Timestamp.from(start));
        params.put("ft", java.sql.Timestamp.from(end));
        params.put("ms", ms);
        params.put("rows", rows);
        params.put("status", status);
        params.put("err", truncate(err));
        jdbc.update("""
            INSERT INTO etl_run_log(runner_id, job_name, biz_date, stage, shard,
                                 started_at, finished_at, duration_ms, rows_affected,
                                 status, error_msg)
            VALUES(:r, :t, :d, :s, :sh, :st, :ft, :ms, :rows, :status, :err)
            """, params);
    }

    private static String truncate(String s) {
        if (s == null) return null;
        return s.length() > 800 ? s.substring(0, 800) : s;
    }
}