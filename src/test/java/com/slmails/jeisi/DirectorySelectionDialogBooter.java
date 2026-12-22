package com.slmails.jeisi;

import javafx.scene.Scene;
import javafx.scene.layout.Pane;
import javafx.stage.Stage;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.testfx.api.FxRobot;
import org.testfx.framework.junit5.ApplicationExtension;
import org.testfx.framework.junit5.Start;

import java.nio.file.Path;
import java.util.ArrayList;

@ExtendWith(ApplicationExtension.class)
class DirectorySelectionDialogBooter {
    private Stage ownerStage;

    @Start
    void start(Stage stage) {
        ownerStage = stage;
        stage.setScene(new Scene(new Pane()));
        stage.show();
    }

    @Test
    void displaysDirectorySelectionDialogUntilClosed(FxRobot robot) {
        AppConfig appConfig = new AppConfig(null);
        ArrayList<Path> directories = new ArrayList<>();
        directories.add(Path.of(System.getProperty("user.home")));
        directories.add(Path.of(".").toAbsolutePath().normalize());
        appConfig.setRegisteredDirectories(directories);

        DirectorySelectionDialog dialog = new DirectorySelectionDialog(appConfig, ownerStage);
        robot.interact(dialog::showAndWait);
    }
}
