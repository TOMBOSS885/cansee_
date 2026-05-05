package com.cansee.app;

import javafx.application.Application;
import javafx.stage.Stage;

/**
 * JavaFX Application entry point for Real-ESRGAN GUI.
 * This class replaces the Swing-based MainFrame.
 */
public class MainFX extends Application {

    @Override
    public void start(Stage stage) {
        MainFrameFX mainFrame = new MainFrameFX();
        mainFrame.show(stage);
    }

    public static void main(String[] args) {
        launch(args);
    }
}
