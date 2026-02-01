package me.asu.simple_etl.dag;

import java.util.*;

public class DagValidator {

    public void validate(DagSpec spec) {
        Map<String, DagSpec.Node> nodeMap = new HashMap<>();
        for (DagSpec.Node n : spec.nodes()) {
            if (n.id() == null || n.id().isBlank()) throw new IllegalArgumentException("Node id empty");
            if (nodeMap.put(n.id(), n) != null) throw new IllegalArgumentException("Duplicate node id: " + n.id());
        }

        for (DagSpec.Edge e : spec.edges()) {
            if (!nodeMap.containsKey(e.from())) throw new IllegalArgumentException("Edge from missing node: " + e.from());
            if (!nodeMap.containsKey(e.to())) throw new IllegalArgumentException("Edge to missing node: " + e.to());
        }

        // cycle detection (Kahn)
        Map<String, Integer> indeg = new HashMap<>();
        Map<String, List<String>> g = new HashMap<>();
        for (String id : nodeMap.keySet()) indeg.put(id, 0);
        for (DagSpec.Edge e : spec.edges()) {
            g.computeIfAbsent(e.from(), k -> new ArrayList<>()).add(e.to());
            indeg.put(e.to(), indeg.get(e.to()) + 1);
        }

        ArrayDeque<String> q = new ArrayDeque<>();
        indeg.forEach((k,v) -> { if (v == 0) q.add(k); });

        int seen = 0;
        while (!q.isEmpty()) {
            String u = q.poll();
            seen++;
            for (String v : g.getOrDefault(u, List.of())) {
                indeg.put(v, indeg.get(v) - 1);
                if (indeg.get(v) == 0) q.add(v);
            }
        }
        if (seen != nodeMap.size()) throw new IllegalArgumentException("Cycle detected in DAG");
    }
}