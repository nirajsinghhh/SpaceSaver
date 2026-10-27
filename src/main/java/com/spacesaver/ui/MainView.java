package com.spacesaver.ui;

import com.spacesaver.config.AppContext;
import com.spacesaver.ui.view.DashboardView;
import com.spacesaver.ui.view.PlaceholderView;
import com.spacesaver.ui.view.Refreshable;
import com.spacesaver.ui.view.SettingsView;
import javafx.geometry.Insets;
import javafx.scene.Node;
import javafx.scene.control.Label;
import javafx.scene.control.Toggle;
import javafx.scene.control.ToggleButton;
import javafx.scene.control.ToggleGroup;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;

import java.util.EnumMap;
import java.util.Map;

public final class MainView extends BorderPane {

    private final AppContext context;
    private final Map<Screen, Node> views = new EnumMap<>(Screen.class);
    private final StackPane content = new StackPane();

    public MainView(AppContext context) {
        this.context = context;
        getStyleClass().add("root-pane");
        setLeft(buildSidebar());
        setCenter(content);
        show(Screen.DASHBOARD);
    }

    private VBox buildSidebar() {
        Label title = new Label("SpaceSaver");
        title.getStyleClass().add("app-title");
        Label subtitle = new Label("Local storage analyzer");
        subtitle.getStyleClass().add("app-subtitle");
        VBox header = new VBox(2, title, subtitle);
        header.setPadding(new Insets(0, 0, 18, 6));

        VBox sidebar = new VBox(4, header);
        sidebar.getStyleClass().add("sidebar");

        ToggleGroup group = new ToggleGroup();
        // Keep one item always selected: re-select if the user clicks the active item.
        group.selectedToggleProperty().addListener((obs, previous, current) -> {
            if (current == null && previous != null) {
                group.selectToggle(previous);
            }
        });

        for (Screen screen : Screen.values()) {
            ToggleButton button = new ToggleButton(screen.title());
            button.setToggleGroup(group);
            button.setMaxWidth(Double.MAX_VALUE);
            button.getStyleClass().add("nav-button");
            button.setOnAction(e -> show(screen));
            if (screen == Screen.DASHBOARD) {
                button.setSelected(true);
            }
            sidebar.getChildren().add(button);
        }

        Region spacer = new Region();
        VBox.setVgrow(spacer, Priority.ALWAYS);
        Label footer = new Label("Offline - all data stays on this PC");
        footer.getStyleClass().add("app-subtitle");
        footer.setWrapText(true);
        sidebar.getChildren().addAll(spacer, footer);
        return sidebar;
    }

    private void show(Screen screen) {
        Node view = views.computeIfAbsent(screen, this::createView);
        content.getChildren().setAll(view);
        if (view instanceof Refreshable refreshable) {
            refreshable.refresh();
        }
    }

    private Node createView(Screen screen) {
        return switch (screen) {
            case DASHBOARD -> new DashboardView(context);
            case SETTINGS -> new SettingsView(context);
            default -> new PlaceholderView(screen);
        };
    }
}