package me.asu.simple_etl.dag;
import me.asu.simple_etl.EtlOrchestrator;
import me.asu.simple_etl.ProgressRepository;
import org.springframework.stereotype.Service;

import java.time.LocalDate;
import java.util.*;
import java.util.concurrent.*;

@Service
public class DagOrchestrator {

    private final ProgressRepository progressRepo;
    private final EtlOrchestrator etlOrchestrator;
    private final ExecutorService exec;

    public DagOrchestrator(
            ProgressRepository progressRepo,
            EtlOrchestrator etlOrchestrator,
            ExecutorService exec
    ) {
        this.progressRepo = progressRepo;
        this.etlOrchestrator = etlOrchestrator;
        this.exec = exec;
    }

    /** run all enabled tables, or a subgraph rooted at roots */
    public void runDag(
            LocalDate day,
            DagSpec dag,
            boolean dryRun) throws Exception {
        Map<String, DagSpec.Node> nodes = new HashMap<>();
        dag.nodes().forEach(n -> nodes.put(n.id(), n));

        Map<String, Integer> indeg = new HashMap<>();
        Map<String, List<String>> g = new HashMap<>();
        nodes.keySet().forEach(id -> indeg.put(id, 0));

        for (DagSpec.Edge e : dag.edges()) {
            g.computeIfAbsent(e.from(), k -> new ArrayList<>()).add(e.to());
            indeg.put(e.to(), indeg.get(e.to()) + 1);
        }

        ArrayDeque<String> ready = new ArrayDeque<>();
        indeg.forEach((k,v) -> { if (v == 0) ready.add(k); });

        CompletionService<String> cs = new ExecutorCompletionService<>(exec);
        int inflight = 0;

        while (!ready.isEmpty()) {
            String id = ready.poll();
            DagSpec.Node node = nodes.get(id);

            cs.submit(() -> {
                if (dryRun) {
                    System.out.println("[DRY] " + id);
                } else {
                    executeNode(day, node);
                }
                return id;
            });
            inflight++;
        }

        while (inflight > 0) {
            Future<String> f = cs.take();
            String done = f.get();
            inflight--;

            for (String to : g.getOrDefault(done, List.of())) {
                indeg.put(to, indeg.get(to) - 1);
                if (indeg.get(to) == 0) {
                    DagSpec.Node n = nodes.get(to);
                    cs.submit(() -> {
                        executeNode(day, n);
                        return to;
                    });
                    inflight++;
                }
            }
        }
    }

    private void executeNode(LocalDate day, DagSpec.Node node) {
        if ("java".equals(node.type()) && "runJob".equals(node.action())) {
            new JavaNodeExecutor(etlOrchestrator, node, day).run();
            return;
        }
        if ("external".equalsIgnoreCase(node.type()) && "exec".equalsIgnoreCase(node.action())) {
            new ExternalNodeExecutor(node, day).run();
            return;
        }
        throw new IllegalArgumentException("Unsupported node: " + node);
    }
}