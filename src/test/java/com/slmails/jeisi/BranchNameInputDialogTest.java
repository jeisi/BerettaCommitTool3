package com.slmails.jeisi;

import javafx.stage.Stage;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.testfx.api.FxRobot;
import org.testfx.framework.junit5.ApplicationExtension;
import org.testfx.framework.junit5.Start;

import java.util.ArrayList;

@ExtendWith(ApplicationExtension.class)
class BranchNameInputDialogTest {
    @Start
    void start(Stage stage) {
        stage.show();
    }

    @Test
    void keepsBranchNameDialogOpenUntilDismissedByUser(FxRobot robot) {
        ArrayList<RepositoryInfo> repositories = new ArrayList<>();
        RepositoryInfo checkedRepository = new RepositoryInfo(true, "checked-repository");
        BranchInfo checkedBranches = new BranchInfo("checked-repository");
        checkedBranches.setCurrentBranch("main");
        checkedBranches.getOtherBranchList().add("release");
        checkedRepository.setBranchInfo(checkedBranches);
        repositories.add(checkedRepository);

        RepositoryInfo uncheckedRepository = new RepositoryInfo(true, "unchecked-repository");
        uncheckedRepository.setChecked("Branch", false);
        BranchInfo uncheckedBranches = new BranchInfo("unchecked-repository");
        uncheckedBranches.setCurrentBranch("main");
        uncheckedBranches.getOtherBranchList().addAll(java.util.List.of("feature/login", "hotfix"));
        uncheckedRepository.setBranchInfo(uncheckedBranches);
        repositories.add(uncheckedRepository);

        BranchNameInputDialog dialog = new BranchNameInputDialog(repositories);
        robot.interact(dialog::showAndWait);
    }
}
