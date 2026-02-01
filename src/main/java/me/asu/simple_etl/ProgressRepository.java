package me.asu.simple_etl;

import me.asu.simple_etl.config.JdbcInfraRegistry;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;

import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.Map;
import java.util.Optional;

@Repository
public class ProgressRepository {
    JdbcInfraRegistry jdbcInfra;

    public ProgressRepository(JdbcInfraRegistry jdbcInfra) {
        this.jdbcInfra = jdbcInfra;
    }

    public void ensureRow(String name, LocalDate day) {
        NamedParameterJdbcTemplate jdbc = jdbcInfra.jdbc("biz");
        jdbc.update("""
                INSERT INTO job_progress (job_name, biz_date, stage, shard_cursor, updated_at)
                VALUES (:n, :d, 'NEW', 0, now())
                ON CONFLICT (job_name, biz_date) DO NOTHING
                """, Map.of("n", name, "d", day));
    }

    public Optional<Progress> get(String name, LocalDate day) {
        NamedParameterJdbcTemplate jdbc = jdbcInfra.jdbc("biz");

        var list = jdbc.query("""
                        SELECT job_name, biz_date, stage, shard_cursor, updated_at, last_error
                        FROM job_progress
                        WHERE job_name = :n and biz_date = :d
                        """, Map.of("n", name, "d", day),
                (rs, i) -> new Progress(
                        rs.getString("job_name"),
                        rs.getObject("biz_date", LocalDate.class),
                        rs.getString("stage"),
                        rs.getInt("shard_cursor"),
                        rs.getObject("updated_at", OffsetDateTime.class),
                        rs.getString("last_error"),
                        rs.getString("status"),
                        rs.getString("locked_by"),
                        rs.getObject("locked_at", OffsetDateTime.class)
                ));
        return list.stream().findFirst();
    }

    /**
     * 原子 claim，下一个 shard
     */
    public Integer claimNextShard(
            String jobName,
            LocalDate day,
            JobConfig.Shard shard
    ) {
        NamedParameterJdbcTemplate jdbc = jdbcInfra.jdbc("biz");
        return claimNextShard(jobName, day, shard.total());
    }

    public Integer claimNextShard(String name,
            LocalDate day,
            int totalShards) {
        NamedParameterJdbcTemplate jdbc = jdbcInfra.jdbc("biz");
        var rows = jdbc.query("""
                        UPDATE job_progress
                        SET shard_cursor = shard_cursor + 1,
                            updated_at = now(),
                            last_error = NULL
                        WHERE job_name = :n
                          AND biz_date = :d
                          AND stage = 'STAGING'
                          AND shard_cursor < :total
                        RETURNING shard_cursor - 1 AS claimed_shard
                        """,
                Map.of("n", name, "d", day, "total", totalShards),
                (rs, i) -> rs.getInt("claimed_shard")
        );
        return rows.isEmpty() ? null : rows.get(0);
    }

    /**
     * 表级独占锁：防止同一天同表被多个 runner 同时跑
     */
    public boolean tryLockJob(String name, LocalDate day, String runnerId, int lockTtlMinutes) {
        NamedParameterJdbcTemplate jdbc = jdbcInfra.jdbc("biz");


        var rows = jdbc.query("""
                        UPDATE job_progress
                        SET locked_by = :r, locked_at = now(), updated_at = now()
                        WHERE  job_name = :n AND biz_date = :d
                          AND (locked_by IS NULL OR locked_at < now() - (:ttl || ' minutes')::interval)
                        RETURNING 1
                        """, Map.of("n", name, "d", day, "r", runnerId, "ttl", lockTtlMinutes),
                (rs, i) -> rs.getInt(1)
        );
        return !rows.isEmpty();
    }

    public String getStage(String name, LocalDate day) {
        NamedParameterJdbcTemplate jdbc = jdbcInfra.jdbc("biz");

        var list = jdbc.query("""
                        SELECT stage FROM job_progress
                        WHERE  job_name = :n AND biz_date = :d
                        """, Map.of("n", name, "d", day),
                (rs, i) -> rs.getString("stage")
        );
        return list.isEmpty() ? null : list.get(0);
    }


    public void updateStage(String name, LocalDate day, String stage, String err) {
        NamedParameterJdbcTemplate jdbc = jdbcInfra.jdbc("biz");

        jdbc.update("""
                UPDATE job_progress
                SET stage = :s, updated_at = now(), last_error = :e
                WHERE job_name = :n and biz_date = :d
                """, Map.of("n", name, "d", day, "s", stage, "e", err));
    }


    public void resetForRebuild(String name, LocalDate day) {
        NamedParameterJdbcTemplate jdbc = jdbcInfra.jdbc("biz");
        jdbc.update("""
                UPDATE job_progress
                SET stage='NEW', shard_cursor=0, updated_at=now(), last_error=NULL
                WHERE job_name=:n AND biz_date=:d
                """, Map.of("n", name, "d", day));
    }

    private static String truncate(String s) {
        if (s == null) return null;
        return s.length() > 500 ? s.substring(0, 500) : s;
    }

}