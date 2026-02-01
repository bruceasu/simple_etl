package me.asu.simple_etl.cli;

import me.asu.log.Log;
import me.asu.uitl.FileLoader;
import me.asu.simple_etl.dag.DagOrchestrator;
import me.asu.simple_etl.dag.DagSpec;
import me.asu.uitl.JacksonUtils;
import picocli.CommandLine;
import picocli.CommandLine.Command;
import picocli.CommandLine.Parameters;

import java.time.LocalDate;

@Command(
    name = "run-dag",
    description = "Run ETL DAG for multiple tables"
)
public class RunDagCmd implements Runnable {
    @CommandLine.Option(names="--config", required = true)
    String cfgFile;

    @Parameters(index = "0", arity = "0..1", description = "Business date (yyyy-MM-dd)")
    LocalDate day = LocalDate.now().minusDays(1);

    @CommandLine.Option(names="--dry-run")
    boolean dryRun;

    private final DagOrchestrator dagOrchestrator;

    public RunDagCmd(DagOrchestrator dagOrchestrator) {
        this.dagOrchestrator = dagOrchestrator;
    }

    @Override
    public void run() {
        try {
            String content = FileLoader.load(cfgFile);
            DagSpec dag = JacksonUtils.deserialize(content, DagSpec.class);
            dagOrchestrator.runDag(day, dag, dryRun);
        } catch (Exception e) {
            Log.info("ETL DAG run failed: {}", e.getMessage());
            throw new RuntimeException(e);
        }
    }
}