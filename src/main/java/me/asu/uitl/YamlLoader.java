package me.asu.uitl;

import me.asu.simple_etl.JobConfig;
import org.yaml.snakeyaml.Yaml;

public class YamlLoader {

    public static JobConfig load(String path) {
        String content = FileLoader.load(path);
        Yaml yaml = new Yaml();
        return yaml.loadAs(content, JobConfig.class);
    }
}