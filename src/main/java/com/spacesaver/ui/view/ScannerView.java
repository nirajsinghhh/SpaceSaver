package com.spacesaver.ui.view;

import com.spacesaver.config.AppContext;
import com.spacesaver.model.ScanError;
import com.spacesaver.model.ScanProgress;
import com.spacesaver.model.ScanResult;
import com.spacesaver.model.ScanStatus;
import com.spacesaver.service.ScanSession;
import com.spacesaver.util.ByteFormat;
import javafx.animation.Animation;
import javafx.animation.KeyFrame;
import javafx.animation.Timeline;
import javafx.concurrent.Task;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.ListView;
import javafx.scene.control.OverrunStyle;
import javafx.scene.control.ProgressBar;
import javafx.scene.control.ScrollPane;
import javafx.scene.control.TextField;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;
import javafx.stage.DirectoryChooser;
import javafx.util.Duration;

import java.io.File;
import java.nio.file.InvalidPathException;
import java.nio.file.Path;
import java.util.concurrent.RejectedExecutionException;
import java.util.logging.Level;
import java.util.logging.Logger;

public final class ScannerView extends ScrollPane {

    private static final Logger LOG = Logger.getLogger(ScannerView.class.getName());

    private final AppContext context;

    private final TextField pathField = new TextField();
    private final Button browseButton = new Button("Browse...");
    private final Button startButton = new Button("Start scan");
    private final Button cancelButton = new Button("Cancel");
    private final ProgressBar progressBar = new ProgressBar(0);
    private final Label filesValue = statValue("0");
    private final Label foldersValue = statValue("0");
    private final Label sizeValue = statValue("0 B");
    private final Label errorsValue = statValue("0");
    private final Label currentPath = new Label();
    private final Label status = new Label();
    private final Label errorHeader = new Label("Items that could not be read");
    private final ListView<String> errorList = new ListView<>();

    private ScanSession session;
    private Timeline poller;

    public ScannerView(AppContext context) {
        this.context = context;

        Label title = new Label("Storage Scanner");
        title.getStyleClass().add("page-title");
        Label subtitle = new Label("Scan a folder or drive to see how much space it uses. "
                + "Links and junctions are never followed.");
        subtitle.getStyleClass().add("page-subtitle");
        subtitle.setWrapText(true);

        pathField.setPromptText("Folder or drive to scan, for example C:\\");
        HBox.setHgrow(pathField, Priority.ALWAYS);
        browseButton.getStyleClass().add("secondary-button");
        startButton.getStyleClass().add("primary-button");
        cancelButton.getStyleClass().add("secondary-button");
        browseButton.setOnAction(e -> browse());
        startButton.setOnAction(e -> startScan());
        cancelButton.setOnAction(e -> cancelScan());

        Label locationLabel = new Label("Location");
        locationLabel.getStyleClass().add("card-title");
        VBox pickerCard = new VBox(10, locationLabel,
                new HBox(8, pathField, browseButton),
                new HBox(8, startButton, cancelButton));
        pickerCard.getStyleClass().add("card");

        progressBar.setMaxWidth(Double.MAX_VALUE);
        progressBar.managedProperty().bind(progressBar.visibleProperty());
        currentPath.setTextOverrun(OverrunStyle.CENTER_ELLIPSIS);
        currentPath.setMaxWidth(Double.MAX_VALUE);
        currentPath.getStyleClass().add("page-subtitle");
        status.setWrapText(true);
        status.getStyleClass().add("status-text");
        HBox stats = new HBox(32,
                statBox("Files", filesValue), statBox("Folders", foldersValue),
                statBox("Size", sizeValue), statBox("Errors", errorsValue));
        VBox progressCard = new VBox(12, progressBar, stats, currentPath, status);
        progressCard.getStyleClass().add("card");

        errorHeader.getStyleClass().add("section-title");
        errorList.setPrefHeight(200);
        errorList.setPlaceholder(new Label("No errors."));
        errorHeader.managedProperty().bind(errorHeader.visibleProperty());
        errorList.managedProperty().bind(errorList.visibleProperty());
        setErrorsVisible(false);

        VBox page = new VBox(14, title, subtitle, pickerCard, progressCard, errorHeader, errorList);
        page.getStyleClass().add("page");
        setContent(page);
        setFitToWidth(true);
        getStyleClass().add("page-scroll");

        setRunning(false);
    }

    // -------------------------------------------------------------- actions

    private void browse() {
        DirectoryChooser chooser = new DirectoryChooser();
        chooser.setTitle("Choose a folder or drive to scan");
        File selected = chooser.showDialog(getScene().getWindow());
        if (selected != null) {
            pathField.setText(selected.getAbsolutePath());
        }
    }

    private void startScan() {
        String text = pathField.getText() == null ? "" : pathField.getText().strip();
        if (text.isEmpty()) {
            setStatus("Choose a folder or drive first.", true);
            return;
        }
        final Path root;
        try {
            root = Path.of(text);
        } catch (InvalidPathException e) {
            setStatus("Invalid path: " + e.getMessage(), true);
            return;
        }

        final ScanSession newSession = new ScanSession();
        session = newSession;

        Task<ScanResult> task = new Task<>() {
            @Override
            protected ScanResult call() {
                return context.scanService().runScan(root, newSession);  // background thread
            }
        };
        task.setOnSucceeded(e -> onFinished(task.getValue())); // FX thread
        task.setOnFailed(e -> onFailed(task.getException())); // FX thread

        resetResults();
        setStatus("Scanning...", false);
        setRunning(true);
        startPolling(newSession);
        try {
            context.executor().execute(task);
        } catch (RejectedExecutionException e) {
            LOG.log(Level.WARNING, "Background executor busy", e);
            stopPolling();
            setRunning(false);
            setStatus("The application is busy. Please try again.", true);
        }
    }

    private void cancelScan() {
        if (session != null) {
            session.cancel();
            cancelButton.setDisable(true);
            setStatus("Cancelling...", false);
        }
    }

    private void onFinished(ScanResult result) {
        stopPolling();
        setRunning(false);
        render(new ScanProgress(result.filesScanned(), result.directoriesScanned(),
                result.bytesScanned(), result.errorCount(), ""));
        currentPath.setText("");

        if (result.status() == ScanStatus.CANCELLED) {
            setStatus("Scan cancelled. Partial results were discarded.", false);
        } else {
            setStatus(String.format("Scan completed in %.1f s. %,d special items (links, junctions, "
                            + "cloud placeholders) were skipped.",
                    result.duration().toMillis() / 1000.0, result.skippedCount()), false);
        }

        errorList.getItems().clear();
        for (ScanError error : result.errorSamples()) {
            errorList.getItems().add(error.path() + "   -   " + error.message());
        }
        if (result.errorCount() > result.errorSamples().size()) {
            errorList.getItems().add(String.format("... and %,d more",
                    result.errorCount() - result.errorSamples().size()));
        }
        setErrorsVisible(result.errorCount() > 0);
    }

    private void onFailed(Throwable error) {
        LOG.log(Level.SEVERE, "Scan task failed", error);
        stopPolling();
        setRunning(false);
        String message = error.getMessage() == null ? error.toString() : error.getMessage();
        setStatus(message.startsWith("Scan failed") ? message : "Could not scan: " + message, true);
    }

    // -------------------------------------------------------------- polling

    private void startPolling(ScanSession polled) {
        stopPolling();
        poller = new Timeline(new KeyFrame(Duration.millis(200), e -> render(polled.progress())));
        poller.setCycleCount(Animation.INDEFINITE);
        poller.play();
    }

    private void stopPolling() {
        if (poller != null) {
            poller.stop();
            poller = null;
        }
    }

    // ------------------------------------------------------------------ rendering

    private void render(ScanProgress p) {
        filesValue.setText(String.format("%,d", p.filesScanned()));
        foldersValue.setText(String.format("%,d", p.directoriesScanned()));
        sizeValue.setText(ByteFormat.format(p.bytesScanned()));
        errorsValue.setText(String.format("%,d", p.errorCount()));
        currentPath.setText(p.currentPath());
    }

    private void resetResults() {
        render(ScanProgress.EMPTY);
        errorList.getItems().clear();
        setErrorsVisible(false);
    }

    private void setRunning(boolean running) {
        startButton.setDisable(running);
        browseButton.setDisable(running);
        pathField.setDisable(running);
        cancelButton.setDisable(!running);
        progressBar.setVisible(running);
        progressBar.setProgress(running ? ProgressBar.INDETERMINATE_PROGRESS : 0);
    }

    private void setErrorsVisible(boolean visible) {
        errorHeader.setVisible(visible);
        errorList.setVisible(visible);
    }

    private void setStatus(String text, boolean error) {
        status.setText(text);
        status.getStyleClass().remove("status-error");
        if (error) {
            status.getStyleClass().add("status-error");
        }
    }

    private static Label statValue(String initial) {
        Label label = new Label(initial);
        label.getStyleClass().add("stat-value");
        return label;
    }

    private static VBox statBox(String caption, Label value) {
        Label captionLabel = new Label(caption);
        captionLabel.getStyleClass().add("stat-label");
        return new VBox(2, value, captionLabel);
    }
}