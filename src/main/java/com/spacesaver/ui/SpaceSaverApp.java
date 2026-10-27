package com.spacesaver.ui;

import com.spacesaver.config.AppContext;
import javafx.application.Application;
import javafx.application.Platform;
import javafx.scene.Scene;
import javafx.scene.control.Alert;
import javafx.stage.Stage;

import java.util.Objects;
import java.util.logging.Level;
import java.util.logging.Logger;

public final class SpaceSaverApp extends Application {

    private static final Logger LOG = Logger.getLogger(SpaceSaverApp.class.getName());

    private AppContext context;
    private Exception startupError;

    @Override
    public void init() {
        Thread.setDefaultUncaughtExceptionHandler((thread, error) ->
                LOG.log(Level.SEVERE, "Uncaught exception in thread " + thread.getName(), error));
        try {
            context = AppContext.create();
        } catch (Exception e) {
            startupError = e;
            LOG.log(Level.SEVERE, "Startup failed", e);
        }
    }

    @Override
    public void start(Stage stage) {
        if (startupError != null) {
            showStartupError(startupError);
            Platform.exit();
            return;
        }

        Scene scene = new Scene(new MainView(context), 1100, 720);
        scene.getStylesheets().add(
                Objects.requireNonNull(getClass().getResource("/css/spacesaver.css")).toExternalForm());

        stage.setTitle("SpaceSaver");
        stage.setMinWidth(900);
        stage.setMinHeight(600);
        stage.setScene(scene);
        stage.show();
    }

    @Override
    public void stop() {
        if (context != null) {
            context.close();
        }
    }

    private static void showStartupError(Exception error) {
        Alert alert = new Alert(Alert.AlertType.ERROR);
        alert.setTitle("SpaceSaver");
        alert.setHeaderText("SpaceSaver could not start");
        alert.setContentText(error.getMessage() == null ? error.toString() : error.getMessage());
        alert.showAndWait();
    }
}