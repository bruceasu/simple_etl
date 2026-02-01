package me.asu.simple_etl;

import me.asu.simple_etl.config.JdbcInfraRegistry;
import me.asu.simple_etl.external.EnrichData;
import me.asu.simple_etl.external.ExternalApiClient;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.transaction.support.TransactionTemplate;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

public class StreamingProcessor {

    private final JdbcInfraRegistry registry;
    private final ExternalApiClient apiClient;

    public StreamingProcessor(
            JdbcInfraRegistry registry,
            ExternalApiClient apiClient
    ) {
        this.registry = registry;
        this.apiClient = apiClient;
    }

    /**
     * 处理一个 shard（比如 hourly shard），从 stg_candidate 流式读取，调用 API enrich，然后批量回写 stg_result
     */
    public void processShard(LocalDate day,
            Instant startTs,
            Instant endTs,
            int batchSize) {
        TransactionTemplate bizTx = registry.tx("biz");
        NamedParameterJdbcTemplate bizJdbc = registry.jdbc("biz");
        bizTx.executeWithoutResult(status -> {
            JdbcTemplate jt = bizJdbc.getJdbcTemplate();
            jt.setFetchSize(1000); // cursor batch
            jt.setMaxRows(0);

            jt.execute((Connection conn) -> {
                // 必须关闭 autocommit 才能 server-side cursor
                conn.setAutoCommit(false);

                // 可选：Postgres 驱动优化（不强制）
//                if (conn.isWrapperFor(PGConnection.class)) {
//                    conn.unwrap(PGConnection.class);
//                }

                String sql = """
                        SELECT biz_date, id, account_id, raw_ts, amount, payload
                        FROM stg_candidate
                        WHERE biz_date = ?
                          AND raw_ts >= ? AND raw_ts < ?
                        ORDER BY id
                        """;

                try (PreparedStatement ps = conn.prepareStatement(sql)) {
                    ps.setFetchSize(1000);
                    ps.setObject(1, day);
                    ps.setObject(2, java.sql.Timestamp.from(startTs));
                    ps.setObject(3, java.sql.Timestamp.from(endTs));

                    try (ResultSet rs = ps.executeQuery()) {
                        List<ResultRow> buffer = new ArrayList<>(batchSize);

                        while (rs.next()) {
                            ResultRow row = mapRow(rs);

                            // 1) enrich（跨 DB / API）
                            EnrichData enrich = apiClient.get(row.accountId());


                            // 3) build output
                            ResultRow out = row.toOutput(enrich);
                            buffer.add(out);

                            if (buffer.size() >= batchSize) {
                                upsertResults(buffer);
                                buffer.clear();
                            }
                        }

                        if (!buffer.isEmpty()) {
                            upsertResults(buffer);
                        }
                    }

                    return null;
                }
            });
        });
    }

    private void upsertResults(List<ResultRow> rows) {
        // 幂等 upsert（避免重复）
        String upsert = """
                INSERT INTO stg_result(biz_date, id,  account_name, updated_at)
                VALUES (:biz_date, :id,:account_name,  now())
                ON CONFLICT (biz_date, id)
                DO UPDATE SET
                  std_ts = EXCLUDED.std_ts,
                  account_name = EXCLUDED.account_name,
                  updated_at = now()
                """;

        var batch = rows.stream().map(r -> Map.<String, Object>of(
                "biz_date", r.bizDate(),
                "id", r.id(),
                "account_name", r.accountName()
        )).toArray(Map[]::new);
        NamedParameterJdbcTemplate bizJdbc = registry.jdbc("biz");
        bizJdbc.batchUpdate(upsert, batch);
    }

    private ResultRow mapRow(ResultSet rs) throws java.sql.SQLException {
        return new ResultRow(
                rs.getObject("biz_date", LocalDate.class),
                rs.getLong("id"),
                rs.getString("account_id"),
                rs.getTimestamp("raw_ts").toInstant(),
                rs.getBigDecimal("amount"),
                rs.getString("payload") // 简化：你也可以取 jsonb 字符串
        );
    }

    // ====== DTOs ======

    public record ResultRow(LocalDate bizDate, long id, String accountId,
                            Instant rawTs, java.math.BigDecimal amount, String payload,
                            String accountName) {

        public ResultRow(LocalDate bizDate, long id, String accountId, Instant rawTs,
                java.math.BigDecimal amount, String payload) {
            this(bizDate, id, accountId, rawTs, amount, payload, null);
        }

        public ResultRow toOutput(EnrichData e) {

            return new ResultRow(bizDate, id, accountId, rawTs, amount, payload,
                    (String)e.data().get("account_name"));
        }
    }
}