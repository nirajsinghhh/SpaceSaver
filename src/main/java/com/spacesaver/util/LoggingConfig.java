package com.spacesaver.util;

import java.io.IOException;
import java.nio.file.Path;
import java.util.logging.FileHandler;
import java.util.logging.Level;
import java.util.logging.Logger;
import java.util.logging.SimpleFormatter;

public final class LoggingConfig {

    private static boolean initialized;

    private LoggingConfig() {
    }

    public static synchronized void init(Path logDir) {
        if (initialized) {
            return;
        }
        initialized = true;
        if (System.getProperty("java.util.logging.SimpleFormatter.format") == null) {
            System.setProperty("java.util.logging.SimpleFormatter.format",
                    "%1$tF %1$tT %4$-7s [%3$s] %5$s%6$s%n");
        }
        try {
            String dir = logDir.toString().replace('\\', '/').replace("%", "%%");
            FileHandler handler = new FileHandler(dir + "/spacesaver-%g.log", 1_000_000, 3, true);
            handler.setEncoding("UTF-8");
            handler.setFormatter(new SimpleFormatter());
            handler.setLevel(Level.INFO);
            Logger.getLogger("").addHandler(handler);
        } catch (IOException | SecurityException e) {
            Logger.getLogger(LoggingConfig.class.getName())
                    .log(Level.WARNING, "File logging unavailable: " + e.getMessage(), e);
        }
    }
}