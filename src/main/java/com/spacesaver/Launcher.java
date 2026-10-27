package com.spacesaver;

import com.spacesaver.ui.SpaceSaverApp;
import javafx.application.Application;

public final class Launcher {

    private Launcher() {
    }

    public static void main(String[] args) {
        Application.launch(SpaceSaverApp.class, args);
    }
}