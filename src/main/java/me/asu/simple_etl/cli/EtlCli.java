package me.asu.simple_etl.cli;

import picocli.CommandLine;
import picocli.CommandLine.Command;

@Command(
        name = "etl",
        mixinStandardHelpOptions = true,
        description = "ETL engine entrypoint",
        subcommands = {
                RunJobCmd.class,
                RunDagCmd.class,
                DryRunCmd.class
        }
)
public class EtlCli implements Runnable {

    @Override
    public void run() {
        // 不带子命令时，显示 help
        CommandLine.usage(this, System.out);
    }
}