package me.asu.simple_etl.dag;

import me.asu.log.Log;
import me.asu.simple_etl.EtlOrchestrator;
import me.asu.simple_etl.JobConfig;

import java.time.LocalDate;
import java.util.Map;

public class JavaNodeExecutor implements Runnable {

    private final EtlOrchestrator etlOrchestrator;
    private final DagSpec.Node node;
    private final LocalDate day;
    public JavaNodeExecutor(
            EtlOrchestrator etlOrchestrator,
            DagSpec.Node node,
            LocalDate day) {
        this.etlOrchestrator = etlOrchestrator;
        this.node = node;
        this.day = day;
    }

    public void run() {
        try {
            JobConfig cfg = node.jobConfig();
            etlOrchestrator.runJob(cfg, day, false);
        } catch (Exception e) {
            Log.error("Failed to run ETL job for node %s on day %s: %s", node.id(), day, e.getMessage());
            throw new RuntimeException(e);
        }
    }
}