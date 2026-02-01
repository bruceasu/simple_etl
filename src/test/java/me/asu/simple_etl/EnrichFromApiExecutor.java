package me.asu.simple_etl;

import me.asu.simple_etl.config.JdbcInfraRegistry;
import me.asu.simple_etl.external.EnrichData;
import me.asu.simple_etl.external.ExternalApiClient;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

public class EnrichFromApiExecutor {
    private final JdbcInfraRegistry registry;
    private final ExternalApiClient api;
    private final ProgressRepository progressRepo;

    public EnrichFromApiExecutor(JdbcInfraRegistry registry,
            ProgressRepository progressRepo,
            ExternalApiClient api) {
        this.registry = registry;
        this.progressRepo = progressRepo;
        this.api = api;
    }

    public void runShard(String jobName, LocalDate day, Instant start, Instant end) {
        progressRepo.claimNextShard(jobName, day, 1); // 1 shard only
        TransactionTemplate bizTx = registry.tx("biz");
        NamedParameterJdbcTemplate bizJdbc = registry.jdbc("biz");
        bizTx.executeWithoutResult(st -> {
            JdbcTemplate jt = bizJdbc.getJdbcTemplate();
            jt.setFetchSize(1000);

            String sql = """
                      SELECT biz_date, id, account_id
                      FROM daily_stmt
                      WHERE biz_date = ?
                        AND raw_ts >= ? AND raw_ts < ?
                      ORDER BY id
                    """;

            List<StgRow> buffer = new ArrayList<>(1000);
            jt.query(con -> {
                con.setAutoCommit(false);
                var ps = con.prepareStatement(sql);
                ps.setFetchSize(1000);
                ps.setObject(1, day);
                ps.setObject(2, java.sql.Timestamp.from(start));
                ps.setObject(3, java.sql.Timestamp.from(end));
                return ps;
            }, rs -> {
                buffer.add(new StgRow(
                        rs.getObject("biz_date", LocalDate.class),
                        rs.getLong("id"),
                        rs.getString("account_id")
                ));

                if (buffer.size() >= 200) { // 外部 API batch size
                    flush(buffer);
                    buffer.clear();
                }
            });

            if (!buffer.isEmpty()) flush(buffer);
        });
    }

    private void flush(List<StgRow> rows) {
        // 1) 批量调用外部 API（强烈建议）
        List<String> accountIds = rows.stream().map(StgRow::accountId).distinct().toList();
        Map<String, EnrichData> enrichMap = api.batchGet(accountIds);

        // 2) 组装 upsert
        String upsert = """
                  INSERT INTO stg_daily_stmt_enrich(biz_date, id, account_id, account_name, updated_at)
                  VALUES (:biz_date, :id, :account_id, :account_name,  now())
                  ON CONFLICT (biz_date, id)
                  DO UPDATE SET
                    account_name = EXCLUDED.account_name,
                    tier = EXCLUDED.tier,
                    updated_at = now()
                """;

        Map<String, Object>[] batch = rows.stream().map(r -> {
            EnrichData e = enrichMap.get(r.accountId());
            return Map.<String, Object>of(
                    "biz_date", r.bizDate(),
                    "id", r.id(),
                    "account_id", r.accountId(),
                    "account_name", e == null ? null : ""+e.data().get("account_name")
            );
        }).toArray(Map[]::new);
        NamedParameterJdbcTemplate bizJdbc = registry.jdbc("biz");
        bizJdbc.batchUpdate(upsert, batch);
    }

    public static record StgRow(LocalDate bizDate, long id, String accountId) {}
}