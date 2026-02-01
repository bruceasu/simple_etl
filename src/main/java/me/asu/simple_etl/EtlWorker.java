package me.asu.simple_etl;

import me.asu.simple_etl.config.JdbcInfraRegistry;
import me.asu.simple_etl.ex.Exceptions;
import me.asu.simple_etl.ex.FailureClassifier;
import me.asu.simple_etl.log.RunLogRepository;
import me.asu.simple_etl.step.*;
import me.asu.uitl.*;
import org.springframework.context.ApplicationContext;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.util.*;
import java.util.concurrent.Callable;
import java.util.concurrent.atomic.AtomicLong;

import static me.asu.uitl.Strings.isNotBlank;

@Service
public class EtlWorker {
    private final SqlBundleRegistry sqlBundleRegistry;
    private final RunLogRepository runLog;
    final JdbcInfraRegistry infra;
    final ApplicationContext applicationContext;

    public EtlWorker(
            JdbcInfraRegistry infra,
            ApplicationContext applicationContext,
            RunLogRepository runLog,
            SqlBundleRegistry sqlBundleRegistry) {
        this.infra = infra;
        this.applicationContext = applicationContext;
        this.runLog = runLog;
        this.sqlBundleRegistry = sqlBundleRegistry;
    }

    public void runShard(JobConfig job, LocalDate day, int shard) {
        Map<String, Object> params = new HashMap<>();
        params.put("day", day);
        params.put("shard", shard);
        params.put("job", job);

        for (Step s : job.steps()) {
            params.put("step", s);
            timed(s.name(), shard,
                    () -> Retry.runWithReturn(
                            () -> executeStep(job, s, day, shard, params),
                            s.options().maxRetries(),
                            Duration.ofMillis(1000L),
                            s.options().backoff()),
                    job, day);
        }
    }

    private long executeStep(JobConfig job, Step s, LocalDate day, int shard, Map<String, Object> params) {
        String t = s.type();
        switch (t) {
        case "sql" -> {
            return instrumentedRun(
                    applicationContext.getBean(StepMonitor.class),
                    job.jobName(),
                    s.name(),
                    s.options(),
                    () -> executeSqlStep(s, params)
            );
        }
        case "dual_read" -> {
            return instrumentedRun(
                    applicationContext.getBean(StepMonitor.class),
                    job.jobName(),
                    s.name(),
                    s.options(),
                    () -> executeDualReadStep(s, params)
            );
        }
        case "bean" -> {
            return instrumentedRun(
                    applicationContext.getBean(StepMonitor.class),
                    job.jobName(),
                    s.name(),
                    s.options(),
                    () -> executeBeanStep(s, params)
            );
        }
        case "external" -> {
            return instrumentedRun(
                    applicationContext.getBean(StepMonitor.class),
                    job.jobName(),
                    s.name(),
                    s.options(),
                    ()-> executeExternalStep(s, day, shard, params)
            );

        }
        default -> throw Exceptions.makeThrow("Unknown step type: %s", t);
        }

    }

    private static long executeExternalStep(Step s, LocalDate day, int shard, Map<String, Object> params) {
        ExternalStepParams p = JacksonUtils.convertToObject(s.args(), ExternalStepParams.class);
        String cmd = TemplateExpander.expand(p.commandTemplate(),
                Map.of("day", day.toString(), "shard", shard, "params", params));

        ProcessSandbox.exec(cmd, s.options().softTimeout(), s.options().timeout()); // 可按 step 配不同超时
        return -1L;
    }

    private long executeBeanStep(Step b, Map<String, Object> params) {
        Map<String, Object> context = new HashMap<>();
        if (params != null) {
            context.putAll(params);
        }
        Map<String, Object> args = b.args();
        BeanStepParams p = JacksonUtils.convertToObject(args, BeanStepParams.class);
        EtlWorkerBean bean = applicationContext.getBean(p.beanName(), EtlWorkerBean.class);
        return Retry.runWithReturn(() -> bean.call(context),
                b.options().maxRetries(),
                Duration.ofMillis(1000L), b.options().backoff());
    }

    private long executeSqlStep(Step s, Map<String, Object> params) {
        Map<String, Object> args = s.args();
        SqlStepParams p = JacksonUtils.convertToObject(args, SqlStepParams.class);

        TransactionTemplate tx = infra.tx(p.datasource());

        applyOptions(tx, s.options());
        return (long) Retry.runWithReturn(() -> {
                    String sql;
                    if (isNotBlank(p.sql())) {
                        sql = p.sql();
                    } else if (isNotBlank(p.sqlKey())) {
                        sql = sqlBundleRegistry.sql(p.sqlKey());
                    } else if (isNotBlank(p.sqlFile())) {
                        sql = FileLoader.load(p.sqlFile());
                    } else {
                        throw new RuntimeException("Can't found the sql: " + s);
                    }

                    return tx.execute(st ->
                            infra.jdbc(p.datasource()).update(sql, params));
                },
                s.options().maxRetries(),
                Duration.ofMillis(1000L), s.options().backoff());
    }

    private long executeDualReadStep(Step s, Map<String, Object> params) {
        DualReadStepParams d = JacksonUtils.convertToObject(s.args(), DualReadStepParams.class);

        var leftJdbc = infra.jdbc(d.leftDs());
        var rightJdbc = infra.jdbc(d.rightDs());
        var targetJdbc = infra.jdbc(d.targetDs());
        List<Map<String, Object>> buffer = new ArrayList<>(d.batchSize());
        leftJdbc.getJdbcTemplate().setFetchSize(d.batchSize());
        AtomicLong result = new AtomicLong();
        leftJdbc.query(d.leftSql(), params, rs -> {
            Map<String, Object> row = new HashMap<>();
            var md = rs.getMetaData();
            for (int i = 1; i <= md.getColumnCount(); i++) {
                row.put(md.getColumnLabel(i), rs.getObject(i));
            }
            buffer.add(row);

            if (buffer.size() >= d.batchSize()) {
                long c = flushJoinBatch(buffer, d, rightJdbc, targetJdbc);
                result.addAndGet(c);
                buffer.clear();
            }
        });

        if (!buffer.isEmpty()) {
            long c = flushJoinBatch(buffer, d, rightJdbc, targetJdbc);
            result.addAndGet(c);
        }

        return result.get();
    }

    private long flushJoinBatch(
            List<Map<String, Object>> leftRows,
            DualReadStepParams d,
            NamedParameterJdbcTemplate rightJdbc,
            NamedParameterJdbcTemplate targetJdbc
    ) {
        // 1️⃣ 提取 join key
        Set<Object> keys = new HashSet<>();
        for (var r : leftRows) keys.add(r.get(d.joinKey()));

        // 2️⃣ 查右表
        Map<Object, Map<String, Object>> rightIndex =
                fetchRightWithCache(rightJdbc, d.rightSql(), d.joinKey(), keys);

        // 3️⃣ join
        List<Map<String, Object>> merged = new ArrayList<>();
        for (var l : leftRows) {
            var r = rightIndex.get(l.get(d.joinKey()));
            if (r != null) {
                Map<String, Object> m = new HashMap<>(l);
                m.putAll(r);
                merged.add(m);
            }
        }

        // 4️⃣ 写回目标 DB（单独事务）
        TransactionTemplate tx = infra.tx(d.targetDs());
        applyOptions(tx, d.options());
        if (!merged.isEmpty()) {
            tx.executeWithoutResult(ts ->
                    targetJdbc.batchUpdate(d.writeSql(), merged.toArray(Map[]::new))
            );
        }

        return merged.size();
    }

    private final LruTtlCache<Object, Map<String, Object>> rightCache =
            new LruTtlCache<>(200_000, Duration.ofMinutes(30)); // 可调

    private Map<Object, Map<String, Object>> fetchRightWithCache(
            NamedParameterJdbcTemplate rightJdbc,
            String rightSqlInKeys,
            String joinKey,
            Set<Object> keys
    ) {
        Map<Object, Map<String, Object>> hit = new HashMap<>();
        Set<Object> miss = new HashSet<>();

        for (Object k : keys) {
            Map<String, Object> v = rightCache.get(k);
            if (v != null) hit.put(k, v);
            else miss.add(k);
        }

        if (!miss.isEmpty()) {
            List<Map<String, Object>> rows =
                    rightJdbc.queryForList(rightSqlInKeys, Map.of("keys", miss));

            Map<Object, Map<String, Object>> fetched = new HashMap<>();
            for (var r : rows) {
                Object k = r.get(joinKey);
                fetched.put(k, r);
            }
            rightCache.putAll(fetched);
            hit.putAll(fetched);
        }
        return hit;
    }

    private void applyOptions(TransactionTemplate tx, StepOptions opt) {
        tx.setTimeout((int) opt.timeout().toSeconds());

        switch (opt.isolation()) {
        case READ_COMMITTED -> tx.setIsolationLevel(TransactionDefinition.ISOLATION_READ_COMMITTED);
        case REPEATABLE_READ -> tx.setIsolationLevel(TransactionDefinition.ISOLATION_REPEATABLE_READ);
        case SERIALIZABLE -> tx.setIsolationLevel(TransactionDefinition.ISOLATION_SERIALIZABLE);
        default -> {
            // DEFAULT: do nothing
        }
        }
    }

    private Long instrumentedRun(
            StepMonitor mon,
            String job, String stepName,
            StepOptions opt,
            java.util.concurrent.Callable<Long> action) {
        long t0 = System.nanoTime();
        mon.stepStart(job, stepName, Map.of());

        // soft timeout watcher（warn-only）
        var scheduler = java.util.concurrent.Executors.newSingleThreadScheduledExecutor();
        var soft = scheduler.schedule(() -> {
            Duration elapsed = Duration.ofNanos(System.nanoTime() - t0);
            mon.stepWarn(job, stepName, "SOFT_TIMEOUT", elapsed, Map.of());
        }, opt.softTimeout().toMillis(), java.util.concurrent.TimeUnit.MILLISECONDS);

        try {
            Long rowCount = action.call();
            Duration elapsed = Duration.ofNanos(System.nanoTime() - t0);

            // SLA breach warn
            if (opt.sla() != null && elapsed.compareTo(opt.sla()) > 0) {
                mon.stepWarn(job, stepName, "SLA_BREACH", elapsed, Map.of("sla_ms", opt.sla().toMillis()));
            }

            mon.stepSuccess(job, stepName, elapsed, rowCount, Map.of());
            return rowCount;
        } catch (Throwable e) {
            Duration elapsed = Duration.ofNanos(System.nanoTime() - t0);
            boolean retryable = FailureClassifier.isRetryable(e);
            mon.stepFailure(job, stepName, elapsed, (Throwable) e, retryable, Map.of());
            throw Exceptions.wrapThrow(e);
        } finally {
            soft.cancel(true);
            scheduler.shutdownNow();
        }
    }

    private void timed(String stage, Integer shard, Callable<Long> action, JobConfig cfg, LocalDate day) {
        Instant st = Instant.now();
        String status = "OK";
        String err = null;
        Long rows = null;
        try {
            rows = action.call();
        } catch (Exception e) {
            status = "FAILED";
            err = e.getMessage();
            throw new RuntimeException(e);
        } finally {
            Instant ft = Instant.now();
            runLog.log(RunnerId.current(), cfg.jobName(), day, stage, shard, st, ft, rows, status, err);
        }
    }
}