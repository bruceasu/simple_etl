package me.asu.simple_etl.step;

public record SqlStepParams(
        String datasource,
        String sqlKey,
        String sqlFile,
        String sql) {

}