package me.asu.simple_etl;

import me.asu.uitl.FileSqlManager;
import org.springframework.stereotype.Component;

@Component
public class SqlBundleRegistry {

    private FileSqlManager manager;

    public SqlBundleRegistry() {
        manager = new FileSqlManager("db/sql/*.sql");
    }

    public void register(String name, String sql) {
        manager.addSql(name, sql);
    }
    public String sql(String name) {
        String b = manager.get(name);
        if (b == null) throw new IllegalArgumentException("Unknown sql key: " + name);
        return b;
    }
}