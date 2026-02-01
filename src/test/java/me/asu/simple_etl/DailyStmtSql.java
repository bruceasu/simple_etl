package me.asu.simple_etl;


import org.springframework.stereotype.Component;

@Component
public class DailyStmtSql {

    public DailyStmtSql(SqlBundleRegistry registry) {
        registry.register("daily_stmt_load", load());
        registry.register("daily_stmt_merge", merge());
        registry.register("daily_stmt_aggregate", aggregate());
    }

    public String load() {
        return """
            INSERT INTO stg_daily_stmt(biz_date, id, raw_ts, std_ts, account_id)
            SELECT
              :biz_date::date as biz_date,
              t.id,
              t.raw_ts,
              date_trunc('second', t.raw_ts) as std_ts,
              t.account_id
            FROM raw_daily_stmt t
            WHERE t.biz_date = :biz_date
              AND t.raw_ts >= :start_ts
              AND t.raw_ts <  :end_ts
            ON CONFLICT (biz_date, id) DO UPDATE
              SET std_ts = EXCLUDED.std_ts,
                  account_id = EXCLUDED.account_id
            """;
    }
    public String merge() {
        return """
            INSERT INTO fact_daily_stmt(biz_date, id, std_ts, account_id)
            SELECT biz_date, id, std_ts, account_id
            FROM stg_daily_stmt
            WHERE biz_date = :biz_date
              AND raw_ts >= :start_ts
              AND raw_ts <  :end_ts
            ON CONFLICT (biz_date, id) DO UPDATE
              SET std_ts = EXCLUDED.std_ts,
                  account_id = EXCLUDED.account_id
            """;
    }

    public String aggregate() {
        return """
            INSERT INTO rpt_daily_summary(biz_date, account_id, cnt)
            SELECT :biz_date::date, account_id, count(*)
            FROM fact_daily_stmt
            WHERE biz_date = :biz_date
            GROUP BY account_id
            ON CONFLICT (biz_date, account_id) DO UPDATE
              SET cnt = EXCLUDED.cnt
            """;
    }
}