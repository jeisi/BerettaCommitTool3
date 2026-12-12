package com.slmails.jeisi;

import javafx.application.Application;
import javafx.fxml.FXMLLoader;
import javafx.scene.Scene;
import javafx.stage.Stage;

import java.io.IOException;

public class App extends Application {
    @Override
    public void start(Stage stage) throws IOException {
        FXMLLoader loader = new FXMLLoader(App.class.getResource("/com/slmails/jeisi/main-window.fxml"));
        Scene scene = new Scene(loader.load(), 1100, 700);
        MainWindowController controller = loader.getController();
        scene.getStylesheets().add(App.class.getResource("/com/slmails/jeisi/main-window.css").toExternalForm());
        stage.setTitle("BerettaCommitTool: " + controller.getSelectedDirectory());
        stage.setMinWidth(780);
        stage.setMinHeight(520);
        stage.setScene(scene);
        AppConfig.Settings settings = controller.getSettings();
        if (settings.hasWindowBounds()) {
            stage.setX(settings.windowX());
            stage.setY(settings.windowY());
            stage.setWidth(settings.windowWidth());
            stage.setHeight(settings.windowHeight());
        }
        controller.applyStatusColumnWidths(settings.statusColumnWidths());
        stage.setOnCloseRequest(event -> {
            try {
                AppConfig.saveSettings(controller.getSelectedDirectory(), stage.getX(), stage.getY(),
                        stage.getWidth(), stage.getHeight(), controller.getStatusColumnWidths());
            } catch (IOException exception) {
                javafx.scene.control.Alert alert = new javafx.scene.control.Alert(javafx.scene.control.Alert.AlertType.ERROR);
                alert.setTitle("Unable to save settings");
                alert.setHeaderText(null);
                alert.setContentText(exception.getMessage());
                alert.showAndWait();
            }
        });
        stage.show();
    }

    public static void main(String[] args) {
        launch(args);
    }
}
