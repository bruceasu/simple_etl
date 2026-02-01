package me.asu.uitl;

import me.asu.log.Log;

import java.time.Duration;
import java.util.Arrays;
import java.util.List;
import java.util.concurrent.TimeUnit;

public class ProcessSandbox {

    public static void exec(String cmd, Duration softTimeout,
            Duration killAfter) {
        try {
            List<String> parts = Arrays.asList(cmd.split(" "));
            Process p = new ProcessBuilder(parts).inheritIO().start();

            long start = System.currentTimeMillis();
            boolean softWarned = false;

            while (p.isAlive()) {
                long elapsed = System.currentTimeMillis() - start;

                if (!softWarned && elapsed > softTimeout.toMillis()) {
                    Log.warn("[WARN] external step running too long: " + cmd);
                    softWarned = true;
                }

                if (elapsed > killAfter.toMillis()) {
                    p.destroyForcibly();
                    throw new RuntimeException("External step killed by timeout");
                }

                Thread.sleep(1000);
            }

            if (p.exitValue() != 0) {
                throw new RuntimeException("External step failed exit=" + p.exitValue());
            }
        } catch (Exception e) {
            if (e instanceof RuntimeException) throw (RuntimeException) e;

            throw new RuntimeException("External exec failed: " + cmd, e);
        }
    }
}