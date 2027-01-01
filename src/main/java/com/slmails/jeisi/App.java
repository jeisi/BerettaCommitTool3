package com.slmails.jeisi;

import javafx.application.Application;
import javafx.application.Platform;
import javafx.fxml.FXMLLoader;
import javafx.scene.Scene;
import javafx.scene.control.Alert;
import javafx.stage.FileChooser;
import javafx.stage.Stage;

import java.io.File;
import java.io.IOException;
import java.nio.file.Path;

public class App extends Application {
    private MainWindowController controller;

    @Override
    public void start(Stage stage) throws IOException {
        AppConfig appConfig = new AppConfig(configPath(getParameters().getRaw().toArray(String[]::new)));
        start(stage, appConfig);
    }

    void start(Stage stage, AppConfig appConfig) throws IOException {
        AppConfig.Settings startupSettings = appConfig.load();
        if (appConfig.getProgramPath("git").isBlank()) {
            FileChooser chooser = new FileChooser();
            chooser.setTitle("Select the Git executable");
            File selectedGit = chooser.showOpenDialog(stage);
            if (selectedGit == null) {
                Alert alert = new Alert(Alert.AlertType.ERROR);
                alert.setTitle("Git is required");
                alert.setHeaderText(null);
                alert.setContentText("Git was not found. Select a Git executable to start the application.");
                alert.showAndWait();
                Platform.exit();
                return;
            }
            appConfig.setProgramPath("git", selectedGit.getAbsolutePath());
        }
        try {
            GitDifftoolConfig.synchronize(appConfig);
        } catch (IOException exception) {
            Alert alert = new Alert(Alert.AlertType.WARNING);
            alert.setTitle("Unable to configure Git difftool");
            alert.setHeaderText(null);
            alert.setContentText(exception.getMessage());
            alert.showAndWait();
        }

        FXMLLoader loader = new FXMLLoader(App.class.getResource("/com/slmails/jeisi/main-window.fxml"));
        loader.setControllerFactory(type -> {
            if (type == MainWindowController.class) {
                return new MainWindowController(appConfig, startupSettings);
            }
            if (type == BranchTabController.class) {
                return new BranchTabController();
            }
            throw new IllegalArgumentException("Unsupported FXML controller: " + type.getName());
        });
        Scene scene = new Scene(loader.load(), 1100, 700);
        controller = loader.getController();
        scene.getStylesheets().add(App.class.getResource("/com/slmails/jeisi/main-window.css").toExternalForm());
        stage.setTitle("BerettaCommitTool: " + controller.getSelectedDirectory());
        stage.setMinWidth(780);
        stage.setMinHeight(520);
        stage.setScene(scene);
        WindowRectangle rectangle = appConfig.getWindowRectangle("MainWindow");
        if (rectangle != null) {
            stage.setX(rectangle.x());
            stage.setY(rectangle.y());
            stage.setWidth(rectangle.width());
            stage.setHeight(rectangle.height());
        }
        AppConfig.Settings settings = controller.getSettings();
        controller.applyStatusColumnWidths(settings.statusColumnWidths());
        stage.setOnCloseRequest(event -> {
            try {
                appConfig.setWindowRectangle("MainWindow", stage.getX(), stage.getY(), stage.getWidth(), stage.getHeight());
                appConfig.save(controller.getSelectedDirectory(), controller.getStatusColumnWidths());
            } catch (IOException exception) {
                javafx.scene.control.Alert alert = new javafx.scene.control.Alert(javafx.scene.control.Alert.AlertType.ERROR);
                alert.setTitle("Unable to save settings");
                alert.setHeaderText(null);
                alert.setContentText(exception.getMessage());
                alert.showAndWait();
            }
        });
        stage.show();
        controller.applyFontSize(appConfig.getPreferences().fontSize());
    }

    MainWindowController getController() {
        return controller;
    }

    public static void main(String[] args) {
        launch(args);
    }

    static Path configPath(String[] args) {
        for (int index = 0; index < args.length; index++) {
            if ("--config-file".equals(args[index])) {
                if (index + 1 >= args.length || args[index + 1].isBlank()) {
                    throw new IllegalArgumentException("--config-file requires a path");
                }
                return Path.of(args[index + 1]);
            }
        }
        return AppConfig.configFilePath();
    }
}
