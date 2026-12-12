package com.slmails.jeisi;

import javafx.application.Application;
import javafx.fxml.FXMLLoader;
import javafx.scene.Scene;
import javafx.stage.Stage;

import java.io.IOException;
import java.nio.file.Path;

public class App extends Application {
    @Override
    public void start(Stage stage) throws IOException {
        FXMLLoader loader = new FXMLLoader(App.class.getResource("/com/slmails/jeisi/main-window.fxml"));
        Scene scene = new Scene(loader.load(), 1100, 700);
        scene.getStylesheets().add(App.class.getResource("/com/slmails/jeisi/main-window.css").toExternalForm());
        stage.setTitle("BerettaCommitTool: " + Path.of(System.getProperty("user.home")));
        stage.setMinWidth(780);
        stage.setMinHeight(520);
        stage.setScene(scene);
        stage.show();
    }

    public static void main(String[] args) {
        launch(args);
    }
}
