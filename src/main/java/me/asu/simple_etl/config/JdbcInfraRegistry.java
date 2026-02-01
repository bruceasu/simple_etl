package me.asu.simple_etl.config;

import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionTemplate;

import java.util.Map;

@Component
public class JdbcInfraRegistry {

    private final Map<String, NamedParameterJdbcTemplate> jdbcMap;
    private final Map<String, TransactionTemplate> txMap;

    public JdbcInfraRegistry(
            Map<String, NamedParameterJdbcTemplate> jdbcMap,
            Map<String, TransactionTemplate> txMap
    ) {
        this.jdbcMap = jdbcMap;
        this.txMap = txMap;
    }

    public NamedParameterJdbcTemplate jdbc(String ds) {
        NamedParameterJdbcTemplate t = jdbcMap.get(ds);
        if (t == null) throw new IllegalArgumentException("Unknown datasource: " + ds);
        return t;
    }

    public TransactionTemplate tx(String ds) {
        TransactionTemplate t = txMap.get(ds);
        if (t == null) throw new IllegalArgumentException("Unknown datasource: " + ds);
        return t;
    }
}