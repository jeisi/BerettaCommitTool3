package com.slmails.jeisi;

import com.slmails.jeisi.status.CommitDialog;
import javafx.scene.Scene;
import javafx.scene.layout.Pane;
import javafx.stage.Stage;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.testfx.api.FxRobot;
import org.testfx.framework.junit5.ApplicationExtension;
import org.testfx.framework.junit5.Start;

import java.nio.file.Path;
import java.util.List;

@ExtendWith(ApplicationExtension.class)
class CommitDialogBooter {
    private Stage ownerStage;

    @Start
    void start(Stage stage) {
        ownerStage = stage;
        stage.setTitle("CommitDialog owner");
        stage.setScene(new Scene(new Pane(), 320, 180));
        stage.show();
    }

    @Test
    void displaysCommitDialogUntilClosed(FxRobot robot) {
        Path currentDirectory = Path.of(".").toAbsolutePath().normalize();
        RepositoryInfo repository = new RepositoryInfo(true, ".", currentDirectory);
        AppConfig appConfig = new AppConfig(null);
        appConfig.addCommitMessageHistory("最初のコミット");
        appConfig.addCommitMessageHistory("２番めのコミット");
        CommitDialog dialog = new CommitDialog(appConfig, ownerStage, List.of(repository));
        robot.interact(dialog::showAndWait);
    }
}
