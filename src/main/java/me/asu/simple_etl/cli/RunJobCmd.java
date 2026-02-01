package me.asu.simple_etl.cli;

import me.asu.log.Log;
import me.asu.simple_etl.EtlOrchestrator;
import me.asu.uitl.FileLoader;
import me.asu.simple_etl.JobConfig;
import me.asu.uitl.JacksonUtils;
import picocli.CommandLine.Command;
import picocli.CommandLine.Option;
import picocli.CommandLine.Parameters;

import java.time.LocalDate;

@Command(
    name = "run-job",
    description = "Run ETL for a single table"
)
public class RunJobCmd implements Runnable {

    @Option(names="--config", required = true)
    String cfgFile;

    @Parameters(index = "0", arity = "0..1", description = "Business date (yyyy-MM-dd)")
    LocalDate day = LocalDate.now().minusDays(1);

    @Option(names = "--force", description = "Force run even if already done")
    boolean force = false;
    @Option(names = "--rebuild", description = "Rebuild the staging table before load")
    boolean rebuild = false;

    private final EtlOrchestrator etlOrchestrator;

    public RunJobCmd(EtlOrchestrator etlOrchestrator) {
        this.etlOrchestrator = etlOrchestrator;
    }

    @Override
    public void run() {
        String content = FileLoader.load(cfgFile);
        JobConfig cfg = JacksonUtils.deserialize(content, JobConfig.class);
        try {
            etlOrchestrator.runJob(cfg, day,false);
        } catch (Exception e) {
            Log.error("ETL job failed.",e);
            throw new RuntimeException(e);
        }
    }
}