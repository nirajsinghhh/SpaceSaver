package com.spacesaver.ui.view;

import com.spacesaver.ui.Screen;
import javafx.scene.control.Label;
import javafx.scene.layout.VBox;

public final class PlaceholderView extends VBox {

    public PlaceholderView(Screen screen) {
        super(14);
        getStyleClass().add("page");

        Label title = new Label(screen.title());
        title.getStyleClass().add("page-title");
        Label description = new Label(screen.description());
        description.getStyleClass().add("page-subtitle");

        Label planned = new Label("Coming in Milestone " + screen.milestone() + ".");
        planned.setWrapText(true);
        VBox card = new VBox(planned);
        card.getStyleClass().add("card");

        getChildren().addAll(title, description, card);
    }
}