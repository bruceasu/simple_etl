package me.asu.simple_etl.config;

import com.zaxxer.hikari.HikariConfig;
import com.zaxxer.hikari.HikariDataSource;
import me.asu.simple_etl.SecretProvider;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.jdbc.datasource.DataSourceTransactionManager;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import javax.sql.DataSource;

@Configuration
public class DataSourceConfig {

    @Bean(name = "srcDataSource")
    public DataSource srcDataSource(SecretProvider secrets) {
        return build(secrets.get("etl-src-db"), 5);
    }

    @Bean("srcJdbc")
    public NamedParameterJdbcTemplate srcJdbc(
            @Qualifier("srcDataSource") DataSource ds) {
        return new NamedParameterJdbcTemplate(ds);
    }

    @Bean("srcTxManager")
    public PlatformTransactionManager srcTxManager(
            @Qualifier("srcDataSource") DataSource ds) {
        return new DataSourceTransactionManager(ds);
    }

    @Bean("srcTx")
    public TransactionTemplate srcTxTemplate(
            @Qualifier("srcTxManager") PlatformTransactionManager tm) {
        return new TransactionTemplate(tm);
    }

    // =====================================
    @Bean(name = "bizDataSource")
    public DataSource bizDataSource(SecretProvider secrets) {
        return build(secrets.get("etl-biz-db"), 15);
    }

    @Bean("bizJdbc")
    public NamedParameterJdbcTemplate bizJdbc(
            @Qualifier("bizDataSource") DataSource ds) {
        return new NamedParameterJdbcTemplate(ds);
    }

    @Bean("bizTxManager")
    public PlatformTransactionManager bizTxManager(
            @Qualifier("bizDataSource") DataSource ds) {
        return new DataSourceTransactionManager(ds);
    }

    @Bean("bizTx")
    public TransactionTemplate bizTxTemplate(
            @Qualifier("bizTxManager") PlatformTransactionManager tm) {
        return new TransactionTemplate(tm);
    }

    private DataSource build(SecretProvider.DbSecret s, int poolSize) {
        HikariConfig cfg = new HikariConfig();
        cfg.setJdbcUrl(s.jdbcUrl());
        cfg.setUsername(s.username());
        cfg.setPassword(s.password());
        cfg.setMaximumPoolSize(poolSize);
        cfg.setMinimumIdle(1);
        cfg.setAutoCommit(false);
        return new HikariDataSource(cfg);
    }

}