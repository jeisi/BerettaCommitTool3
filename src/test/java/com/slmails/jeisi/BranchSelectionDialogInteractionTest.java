package com.slmails.jeisi;

import com.slmails.jeisi.branch.BranchSelectionType;
import javafx.application.Platform;
import javafx.scene.Scene;
import javafx.scene.layout.Pane;
import javafx.stage.Stage;
import javafx.stage.Window;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.testfx.api.FxRobot;
import org.testfx.framework.junit5.ApplicationExtension;
import org.testfx.framework.junit5.Start;

import java.util.ArrayList;
import java.util.Optional;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.testfx.util.WaitForAsyncUtils.waitFor;

@ExtendWith(ApplicationExtension.class)
class BranchSelectionDialogInteractionTest {
    private Stage ownerStage;

    @Start
    void start(Stage stage) {
        ownerStage = stage;
        stage.setScene(new Scene(new Pane()));
        stage.show();
    }

    @Test
    void doubleClickingBranchReturnsSelectedBranch(FxRobot robot) throws Exception {
        ArrayList<RepositoryInfo> repositories = new ArrayList<>();
        RepositoryInfo repository = new RepositoryInfo(true, "sample-repository");
        BranchInfo branchInfo = new BranchInfo(repository.getDirectory());
        branchInfo.setCurrentBranch("main");
        branchInfo.getOtherBranchList().add("develop");
        repository.setBranchInfo(branchInfo);
        repositories.add(repository);

        BranchSelectionDialog dialog = new BranchSelectionDialog(
                repositories, BranchSelectionType.CHANGE, new AppConfig(null), ownerStage);
        AtomicReference<Optional<String>> result = new AtomicReference<>();
        robot.interact(() -> Platform.runLater(() -> result.set(dialog.showAndWait())));

        waitFor(10, TimeUnit.SECONDS, () -> Window.getWindows().stream()
                .anyMatch(window -> window.isShowing()
                        && window instanceof Stage stage
                        && "Select branch".equals(stage.getTitle())));
        robot.targetWindow("Select branch");
        robot.doubleClickOn("develop");

        waitFor(10, TimeUnit.SECONDS, () -> result.get() != null);
        assertEquals(Optional.of("develop"), result.get());
    }
}
