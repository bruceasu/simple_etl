package me.asu.simple_etl;

public interface SecretProvider {
    DbSecret get(String name);
    public record DbSecret(
            String jdbcUrl,
            String username,
            String password
    ) {}
}