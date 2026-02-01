package me.asu.uitl;

import java.io.InputStream;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;

public class FileLoader  {

    public static String load(String url) {
        try {
            if (url == null || url.isEmpty()) {
                throw new IllegalArgumentException("URL is null or empty");
            }
            if (url.startsWith("classpath:")) {
                String path = url.substring("classpath:".length());
                try (InputStream in = FileLoader.class.getClassLoader().getResourceAsStream(path)) {
                    if (in == null) {
                        throw new IllegalArgumentException("Resource not found in classpath: " + path);
                    }
                    return new String(in.readAllBytes(), StandardCharsets.UTF_8);
                }
            }
            URI uri = URI.create(url);
            String scheme = uri.getScheme();
            if (scheme == null || "file".equalsIgnoreCase(scheme)) {
                Path path = Paths.get(uri);
                if (Files.exists(path)) {
                    return Files.readString(Paths.get(uri), StandardCharsets.UTF_8);
                }
                // try classpath
                try(InputStream in = FileLoader.class.getClassLoader().getResourceAsStream(url)) {
                    if (in != null) {
                        return new String(in.readAllBytes(), StandardCharsets.UTF_8);
                    } else {
                        throw new IllegalArgumentException("File not found: " + path);
                    }
                }
            }
            if ("http".equals(scheme) || "https".equals(scheme)) {
                try (InputStream in = uri.toURL().openStream()) {
                    return new String(in.readAllBytes(), StandardCharsets.UTF_8);
                }
            }
            if ("s3".equals(scheme)) {
                // 占位：你现在可以不实现
                throw new UnsupportedOperationException("s3 not enabled yet");
            }
            throw new IllegalArgumentException("Unsupported scheme: " + scheme);
        } catch (Exception e) {
            throw new RuntimeException("Failed to load config: " + url, e);
        }
    }
}