package com.spacesaver.config;

import com.spacesaver.repository.Database;
import com.spacesaver.repository.ScanRepository;
import com.spacesaver.service.DashboardService;
import com.spacesaver.service.DriveService;
import com.spacesaver.util.BackgroundExecutor;
import com.spacesaver.util.LoggingConfig;

import java.io.IOException;
import java.util.logging.Logger;

public final class AppContext implements AutoCloseable {

    private static final Logger LOG = Logger.getLogger(AppContext.class.getName());

    private final AppPaths paths;
    private final int schemaVersion;
    private final BackgroundExecutor executor;
    private final DashboardService dashboardService;

    private AppContext(AppPaths paths, int schemaVersion, BackgroundExecutor executor,
                       DashboardService dashboardService) {
        this.paths = paths;
        this.schemaVersion = schemaVersion;
        this.executor = executor;
        this.dashboardService = dashboardService;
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
        DashboardService dashboardService = new DashboardService(new DriveService(), scanRepository);
        BackgroundExecutor executor = new BackgroundExecutor(2, 64);
        return new AppContext(paths, version, executor, dashboardService);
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

    @Override
    public void close() {
        executor.shutdown();
    }
}