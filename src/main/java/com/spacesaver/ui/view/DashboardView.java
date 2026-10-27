package com.spacesaver.ui.view;

import com.spacesaver.config.AppContext;
import com.spacesaver.model.DriveInfo;
import com.spacesaver.model.ScanSummary;
import com.spacesaver.service.DashboardService;
import com.spacesaver.util.ByteFormat;
import javafx.concurrent.Task;
import javafx.scene.control.Label;
import javafx.scene.control.ProgressBar;
import javafx.scene.control.ScrollPane;
import javafx.scene.layout.VBox;

import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.time.format.FormatStyle;
import java.util.concurrent.RejectedExecutionException;
import java.util.logging.Level;
import java.util.logging.Logger;

public final class DashboardView extends ScrollPane implements Refreshable {

    private static final Logger LOG = Logger.getLogger(DashboardView.class.getName());
    private static final DateTimeFormatter TIME_FORMAT =
            DateTimeFormatter.ofLocalizedDateTime(FormatStyle.MEDIUM, FormatStyle.SHORT)
                    .withZone(ZoneId.systemDefault());

    private final AppContext context;
    private final Label loadStatus = new Label();
    private final VBox drivesBox = new VBox(12);
    private final VBox scansBox = new VBox(6);
    private long refreshCounter;

    public DashboardView(AppContext context) {
        this.context = context;

        Label title = new Label("Dashboard");
        title.getStyleClass().add("page-title");
        Label subtitle = new Label("Overview of your drives and recent scans.");
        subtitle.getStyleClass().add("page-subtitle");
        loadStatus.getStyleClass().add("page-subtitle");

        VBox scansCard = new VBox(scansBox);
        scansCard.getStyleClass().add("card");

        Label dbText = new Label("Local database ready (schema version " + context.schemaVersion() + ")\n"
                + context.paths().databaseFile());
        dbText.setWrapText(true);
        VBox dbCard = new VBox(dbText);
        dbCard.getStyleClass().add("card");

        VBox page = new VBox(14,
                title, subtitle, loadStatus,
                sectionHeader("Drives"), drivesBox,
                sectionHeader("Recent scans"), scansCard,
                sectionHeader("Local database"), dbCard);
        page.getStyleClass().add("page");

        setContent(page);
        setFitToWidth(true);
        getStyleClass().add("page-scroll");
    }

    @Override
    public void refresh() {
        final long ticket = ++refreshCounter;
        loadStatus.setText("Loading...");

        Task<DashboardService.Snapshot> task = new Task<>() {
            @Override
            protected DashboardService.Snapshot call() {
                return context.dashboardService().load();
            }
        };
        task.setOnSucceeded(e -> {
            if (ticket == refreshCounter) {
                render(task.getValue());
            }
        });
        task.setOnFailed(e -> {
            Throwable error = task.getException();
            LOG.log(Level.SEVERE, "Dashboard refresh failed", error);
            if (ticket == refreshCounter) {
                loadStatus.setText("Could not load dashboard data: " + error.getMessage());
            }
        });

        try {
            context.executor().execute(task);
        } catch (RejectedExecutionException e) {
            LOG.log(Level.WARNING, "Background executor busy", e);
            loadStatus.setText("Application is busy, please try again.");
        }
    }

    private void render(DashboardService.Snapshot snapshot) {
        loadStatus.setText("");

        drivesBox.getChildren().clear();
        if (snapshot.drives().isEmpty()) {
            drivesBox.getChildren().add(new Label("No drives detected."));
        }
        for (DriveInfo drive : snapshot.drives()) {
            drivesBox.getChildren().add(driveCard(drive));
        }

        scansBox.getChildren().clear();
        if (snapshot.recentScans().isEmpty()) {
            scansBox.getChildren().add(new Label("No scans yet. Scanning arrives in Milestone 2."));
        }
        for (ScanSummary scan : snapshot.recentScans()) {
            Label row = new Label(TIME_FORMAT.format(scan.startedAt()) + "  |  " + scan.rootPath()
                    + "  |  " + scan.status() + "  |  " + scan.filesScanned() + " files, "
                    + ByteFormat.format(scan.bytesScanned()));
            row.setWrapText(true);
            scansBox.getChildren().add(row);
        }
    }

    private static VBox driveCard(DriveInfo drive) {
        Label name = new Label(drive.root());
        name.getStyleClass().add("card-title");

        ProgressBar bar = new ProgressBar(drive.usedFraction());
        bar.setMaxWidth(Double.MAX_VALUE);
        if (drive.usedFraction() >= 0.90) {
            bar.getStyleClass().add("progress-critical");
        }

        Label detail = new Label(String.format("%s used of %s - %s free (%.0f%% used)",
                ByteFormat.format(drive.usedBytes()),
                ByteFormat.format(drive.totalBytes()),
                ByteFormat.format(drive.freeBytes()),
                drive.usedFraction() * 100));

        VBox card = new VBox(8, name, bar, detail);
        card.getStyleClass().add("card");
        return card;
    }

    private static Label sectionHeader(String text) {
        Label label = new Label(text);
        label.getStyleClass().add("section-title");
        return label;
    }
}