package com.spacesaver.config;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

public record AppPaths(Path dataDir) {

    public static final String DATA_DIR_PROPERTY = "spacesaver.dataDir";

    public AppPaths {
        if (dataDir == null) {
            throw new IllegalArgumentException("dataDir must not be null");
        }
    }

    public static AppPaths resolve() {
        String override = System.getProperty(DATA_DIR_PROPERTY);
        Path base;
        if (override != null && !override.isBlank()) {
            base = Path.of(override);
        } else {
            String localAppData = System.getenv("LOCALAPPDATA");
            Path root = (localAppData != null && !localAppData.isBlank())
                    ? Path.of(localAppData)
                    : Path.of(System.getProperty("user.home"), "AppData", "Local");
            base = root.resolve("SpaceSaver");
        }
        return new AppPaths(base.toAbsolutePath().normalize());
    }

    public Path databaseFile() {
        return dataDir.resolve("spacesaver.db");
    }

    public Path logDir() {
        return dataDir.resolve("logs");
    }

    public void ensureDirectories() throws IOException {
        Files.createDirectories(logDir());
    }
}