package com.spacesaver.config;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class AppPathsTest {

    @Test
    void overridePropertyControlsDataDirectory(@TempDir Path tmp) {
        String previous = System.getProperty(AppPaths.DATA_DIR_PROPERTY);
        System.setProperty(AppPaths.DATA_DIR_PROPERTY, tmp.toString());
        try {
            AppPaths paths = AppPaths.resolve();
            assertEquals(tmp.toAbsolutePath().normalize(), paths.dataDir());
            assertEquals(paths.dataDir().resolve("spacesaver.db"), paths.databaseFile());
            assertEquals(paths.dataDir().resolve("logs"), paths.logDir());
        } finally {
            if (previous == null) {
                System.clearProperty(AppPaths.DATA_DIR_PROPERTY);
            } else {
                System.setProperty(AppPaths.DATA_DIR_PROPERTY, previous);
            }
        }
    }

    @Test
    void ensureDirectoriesCreatesLogDirectory(@TempDir Path tmp) throws IOException {
        AppPaths paths = new AppPaths(tmp.resolve("SpaceSaver"));
        paths.ensureDirectories();
        assertTrue(Files.isDirectory(paths.logDir()));
    }
}