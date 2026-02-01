package me.asu.simple_etl;

import java.util.UUID;

public final class RunnerId {
    private static final String ID =
            System.getenv().getOrDefault("HOSTNAME", UUID.randomUUID().toString());
    public static String current() { return ID; }
}