package me.asu.uitl;

import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.security.MessageDigest;
import java.util.HexFormat;

public class ArtifactCache {

    private final Path root;

    public ArtifactCache(Path root) {
        this.root = root;
    }

    public Cached put(String name, String content) {
        String sha = sha256(content);
        try {
            Path dir = root.resolve(name).resolve(sha);
            Files.createDirectories(dir);
            Path file = dir.resolve("artifact");
            Files.writeString(file, content, StandardCharsets.UTF_8,
                    StandardOpenOption.CREATE, StandardOpenOption.TRUNCATE_EXISTING);
            return new Cached(name, sha, file);
        } catch (Exception e) {
            throw new RuntimeException("cache put failed", e);
        }
    }

    public void setCurrent(String name, String sha) {
        try {
            Path p = root.resolve(name).resolve("current");
            Files.createDirectories(p.getParent());
            Files.writeString(p, sha, StandardCharsets.UTF_8,
                    StandardOpenOption.CREATE, StandardOpenOption.TRUNCATE_EXISTING);
        } catch (Exception e) {
            throw new RuntimeException("set current failed", e);
        }
    }

    public String getCurrent(String name) {
        try {
            Path p = root.resolve(name).resolve("current");
            return Files.exists(p) ? Files.readString(p, StandardCharsets.UTF_8).trim() : null;
        } catch (Exception e) {
            throw new RuntimeException("get current failed", e);
        }
    }

    public Path resolve(String name, String sha) {
        Path p = root.resolve(name).resolve(sha).resolve("artifact");
        if (!Files.exists(p)) throw new IllegalStateException("artifact not found: " + name + "@" + sha);
        return p;
    }

    private static String sha256(String s) {
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            byte[] d = md.digest(s.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(d);
        } catch (Exception e) {
            throw new RuntimeException(e);
        }
    }

    public record Cached(String name, String sha, Path file) {}
}