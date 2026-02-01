package me.asu.simple_etl.step;

public record DualReadStepParams(
        // left side（大表，必须 streaming）
        String leftDs,
        String leftSql,

        // right side（小表 / 外部 lookup）
        String rightDs,
        String rightSql,    // 必须支持 IN (:keys)

        // write-back
        String targetDs,
        String writeSql,

        String joinKey,       // e.g. "account_id"
        int batchSize,        // e.g. 500

        StepOptions options
)  {}