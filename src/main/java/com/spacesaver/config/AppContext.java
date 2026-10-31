package com.spacesaver.config;

import com.spacesaver.repository.Database;
import com.spacesaver.repository.FileRepository;
import com.spacesaver.repository.ScanRepository;
import com.spacesaver.scanner.FileScanner;
import com.spacesaver.service.DashboardService;
import com.spacesaver.service.DriveService;
import com.spacesaver.service.ScanService;
import com.spacesaver.util.BackgroundExecutor;
import com.spacesaver.util.LoggingConfig;

import java.io.IOException;
import java.time.Clock;
import java.time.Instant;
import java.util.logging.Logger;

public final class AppContext implements AutoCloseable {

    private static final Logger LOG = Logger.getLogger(AppContext.class.getName());

    private final AppPaths paths;
    private final int schemaVersion;
    private final BackgroundExecutor executor;
    private final DashboardService dashboardService;
    private final ScanService scanService;

    private AppContext(AppPaths paths, int schemaVersion, BackgroundExecutor executor,
                       DashboardService dashboardService, ScanService scanService) {
        this.paths = paths;
        this.schemaVersion = schemaVersion;
        this.executor = executor;
        this.dashboardService = dashboardService;
        this.scanService = scanService;
    }

    public static AppContext create() throws IOException {
        AppPaths paths = AppPaths.resolve();
        paths.ensureDirectories();
        LoggingConfig.init(paths.logDir());
        LOG.info("Data directory: " + paths.dataDir());

        Database database = new Database(paths.databaseFile());
        int version = database.initialize();
        LOG.info("Database ready: " + paths.databaseFile() + " (schema version " + version + ")");

        ScanRepository scanRepository = new ScanRepository(database);
        FileRepository fileRepository = new FileRepository(database);

        int interrupted = scanRepository.failStaleRunningScans(Instant.now());
        if (interrupted > 0) {
            LOG.warning(interrupted + " scan(s) from a previous session were interrupted and marked FAILED");
        }

        DashboardService dashboardService = new DashboardService(new DriveService(), scanRepository);
        ScanService scanService = new ScanService(new FileScanner(), scanRepository, fileRepository,
                Clock.systemUTC());
        BackgroundExecutor executor = new BackgroundExecutor(2, 64);
        return new AppContext(paths, version, executor, dashboardService, scanService);
    }

    public AppPaths paths() {
        return paths;
    }

    public int schemaVersion() {
        return schemaVersion;
    }

    public BackgroundExecutor executor() {
        return executor;
    }

    public DashboardService dashboardService() {
        return dashboardService;
    }

    public ScanService scanService() {
        return scanService;
    }

    @Override
    public void close() {
        executor.shutdown();
    }
}