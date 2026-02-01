package me.asu.simple_etl;

import me.asu.simple_etl.step.Step;

import java.util.List;

public record JobConfig(
        String jobName,
        boolean enabled,
        Shard shard,
        int parallelism,
        List<Step> steps         // 任意多步
){


public record Shard(
        ShardType type,    // hourly | daily
        int total
) {}

public enum ShardType {
    hourly,
    daily,
    monthly,
    yearly
}
}