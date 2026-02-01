package me.asu.simple_etl;

import me.asu.simple_etl.cli.*;
import me.asu.simple_etl.dag.DagOrchestrator;
import org.springframework.boot.CommandLineRunner;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.jdbc.autoconfigure.DataSourceAutoConfiguration;
import org.springframework.context.annotation.Bean;
import picocli.CommandLine;

@SpringBootApplication(
		exclude = {
				DataSourceAutoConfiguration.class
		}
)
public class SimpleEtlApplication {

	public static void main(String[] args) {
		SpringApplication.run(SimpleEtlApplication.class, args);
	}

	@Bean
	CommandLineRunner picocliRunner(
			EtlOrchestrator etlOrchestrator,
			DagOrchestrator dagOrchestrator
	) {
		return args -> {
			EtlCli root = new EtlCli();
			CommandLine cmd = new CommandLine(root);

			// 手动注入子命令（避免复杂的 Spring 集成）
//			cmd.addSubcommand("run-table", new RunTableCmd(configRepo, tableOrchestrator));
//			cmd.addSubcommand("run-dag", new RunDagCmd(dagOrchestrator));
//			cmd.addSubcommand("validate-config", new ValidateConfigCmd(configRepo));
//			cmd.addSubcommand("dry-run", new DryRunCmd(configRepo));
			try {
				int exit = cmd.execute(args);
				System.exit(exit);
			} catch (IllegalArgumentException e) {
				e.printStackTrace();
				System.exit(1);
			} catch (org.springframework.jdbc.CannotGetJdbcConnectionException e) {
				e.printStackTrace();
				System.exit(3);
			} catch (Exception e) {
				e.printStackTrace();
				System.exit(2);
			}


		};
	}

}