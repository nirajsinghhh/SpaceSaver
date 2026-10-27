package com.spacesaver.ui.view;

import com.spacesaver.config.AppContext;
import javafx.scene.control.Label;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.VBox;

public final class SettingsView extends VBox {

    public SettingsView(AppContext context) {
        super(14);
        getStyleClass().add("page");

        Label title = new Label("Settings");
        title.getStyleClass().add("page-title");
        Label subtitle = new Label("Application and storage configuration.");
        subtitle.getStyleClass().add("page-subtitle");

        GridPane grid = new GridPane();
        grid.setHgap(18);
        grid.setVgap(10);
        addRow(grid, 0, "Data folder", context.paths().dataDir().toString());
        addRow(grid, 1, "Database file", context.paths().databaseFile().toString());
        addRow(grid, 2, "Log folder", context.paths().logDir().toString());
        addRow(grid, 3, "Schema version", String.valueOf(context.schemaVersion()));
        addRow(grid, 4, "Java", System.getProperty("java.version"));
        addRow(grid, 5, "JavaFX", System.getProperty("javafx.runtime.version", "unknown"));
        addRow(grid, 6, "Network access", "None (offline-only)");

        VBox card = new VBox(grid);
        card.getStyleClass().add("card");

        getChildren().addAll(title, subtitle, card);
    }

    private static void addRow(GridPane grid, int row, String label, String value) {
        Label key = new Label(label);
        key.getStyleClass().add("card-title");
        Label val = new Label(value);
        val.setWrapText(true);
        grid.add(key, 0, row);
        grid.add(val, 1, row);
    }
}