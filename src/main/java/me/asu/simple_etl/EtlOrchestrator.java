package me.asu.simple_etl;

import me.asu.simple_etl.log.RunLogRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.time.LocalDate;
import java.util.Optional;
import java.util.concurrent.*;

@Service
public class EtlOrchestrator {
    private final RunLogRepository runLogRepo;
    private final ProgressRepository progressRepo;
    private final EtlWorker worker;
    private final ExecutorService exec;

    public EtlOrchestrator(
            ProgressRepository progressRepo,
            EtlWorker worker,
            ExecutorService exec,
            RunLogRepository runLogRepo
    ) {
        this.progressRepo = progressRepo;
        this.worker = worker;
        this.exec = exec;
        this.runLogRepo = runLogRepo;
    }

    public void runJob(
            JobConfig cfg,
            LocalDate day,
            boolean force)  {
        progressRepo.ensureRow(cfg.jobName(), day);
        // 表级锁：避免重复触发导致双跑
        if (!progressRepo.tryLockJob(cfg.jobName(), day, RunnerId.current(), 60)) {
            // 已被别的 runner 占用：视为“跳过”
            return;
        }

        Optional<Progress> progress = progressRepo.get(cfg.jobName(), day);
        if (progress.isPresent()) {
            String stage = progress.get().stage();
            if (!force && stage.equals("DONE")) {
                // 已完成，跳过
                return;
            }
        }
        progressRepo.resetForRebuild(cfg.jobName(), day);
        int parallelism = cfg.parallelism();
        for (int i = 0; i < parallelism; i++) {
            exec.submit(() -> {
                while (true) {
                    Integer shard = progressRepo.claimNextShard(
                            cfg.jobName(), day, cfg.shard()
                    );
                    if (shard == null) return;
                    worker.runShard(cfg, day, shard);
                }
            });
        }
    }
}