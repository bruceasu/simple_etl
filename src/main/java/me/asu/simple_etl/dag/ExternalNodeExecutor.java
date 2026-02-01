package me.asu.simple_etl.dag;

import me.asu.log.Log;
import me.asu.simple_etl.EtlOrchestrator;
import me.asu.simple_etl.JobConfig;
import me.asu.uitl.ProcessSandbox;
import me.asu.uitl.TemplateExpander;

import java.time.Duration;
import java.time.LocalDate;
import java.util.HashMap;

public class ExternalNodeExecutor implements Runnable {

    private final DagSpec.Node node;
    private final LocalDate day;
    public ExternalNodeExecutor(
            DagSpec.Node node,
            LocalDate day) {
        this.node = node;
        this.day = day;
    }

    public void run() {
        try {
            String rawCmd = String.valueOf(node.args().get("cmd"));
            long timeout =Long.parseLong(""+node.args().get("timeout"));
            long killAfterTimeout = Long.parseLong(""+node.args().get("killAfterTimeout"));
            HashMap<String, Object> ctx = new HashMap<>();
            ctx.put("day", day);
            ctx.putAll(node.args());
            String cmd = TemplateExpander.expand(rawCmd, ctx);
            ProcessSandbox.exec(cmd, Duration.ofMillis(timeout),
                    Duration.ofMillis(killAfterTimeout));
        } catch (Exception e) {
            Log.error("Failed to run ETL job for node %s on day %s: %s", node.id(), day, e.getMessage());
            throw new RuntimeException(e);
        }
    }
}