package me.asu.simple_etl.cli;

import me.asu.log.Log;
import me.asu.uitl.FileLoader;
import me.asu.simple_etl.JobConfig;
import me.asu.uitl.JacksonUtils;
import picocli.CommandLine.Command;
import picocli.CommandLine.Option;

import java.time.LocalDate;
import java.util.List;

@Command(
    name = "dry-run",
    description = "Dry run ETL DAG without executing SQL"
)
public class DryRunCmd implements Runnable {
    @Option(names="--config", required = true)
    String cfgFile;

    @Option(names = "--day", required = true)
    LocalDate day;

    @Option(names = "--roots", split = ",")
    List<String> roots;

    @Override
    public void run() {
        String content = FileLoader.load(cfgFile);
        JobConfig c = JacksonUtils.deserialize(content, JobConfig.class);

        Log.info("DRY RUN for day=" + day);
        Log.info("--------------------------------");

      Log.info(
                "JobName=%s shard=%s[%d] ",
                c.jobName(),
                c.shard().type(),
                c.shard().total()
        );
    }
}