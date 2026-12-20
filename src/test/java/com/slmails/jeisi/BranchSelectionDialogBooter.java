package com.slmails.jeisi;

import com.slmails.jeisi.branch.BranchInfo;
import com.slmails.jeisi.branch.BranchSelectionDialog;
import com.slmails.jeisi.branch.BranchSelectionType;
import javafx.scene.Scene;
import javafx.scene.layout.Pane;
import javafx.stage.Stage;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.testfx.api.FxRobot;
import org.testfx.framework.junit5.ApplicationExtension;
import org.testfx.framework.junit5.Start;

import java.util.ArrayList;

@ExtendWith(ApplicationExtension.class)
class BranchSelectionDialogBooter {
    private Stage ownerStage;

    @Start
    void start(Stage stage) {
        ownerStage = stage;
        stage.setScene(new Scene(new Pane()));
        stage.show();
    }

    @Test
    void displaysBranchSelectionDialogUntilClosed(FxRobot robot) {
        ArrayList<RepositoryInfo> repositories = new ArrayList<>();
        RepositoryInfo repository = new RepositoryInfo(true, "sample-repository");
        BranchInfo branchInfo = new BranchInfo(repository.getDirectory());
        branchInfo.setCurrentBranch("main");
        branchInfo.getOtherBranchList().add("develop");
        branchInfo.getRemoteBranchList().add("remotes/origin/main");
        repository.setBranchInfo(branchInfo);
        repositories.add(repository);

        BranchSelectionDialog dialog = new BranchSelectionDialog(
                repositories, BranchSelectionType.CHANGE, new AppConfig(null), ownerStage);
        robot.interact(dialog::showAndWait);
    }
}
