package me.asu.simple_etl.dag;

import me.asu.simple_etl.JobConfig;

import java.util.List;
import java.util.Map;

public record DagSpec(
        String name,
        List<Node> nodes,
        List<Edge> edges) {
    public record Node(
            String id,
            JobConfig jobConfig,
            String type,    // "java" | "external"
            String action,  // "runTable" | "exec"
            Map<String, Object> args
    ) {}

    public record Edge(
            String from,
            String to) {}
}