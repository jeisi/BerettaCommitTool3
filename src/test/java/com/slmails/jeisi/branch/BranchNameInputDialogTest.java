package com.slmails.jeisi.branch;

import com.slmails.jeisi.AppConfig;
import com.slmails.jeisi.RepositoryInfo;
import com.slmails.jeisi.WindowRectangle;
import javafx.application.Platform;
import javafx.scene.Scene;
import javafx.scene.Node;
import javafx.scene.control.TextField;
import javafx.scene.layout.Pane;
import javafx.stage.Stage;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.testfx.api.FxRobot;
import org.testfx.framework.junit5.ApplicationExtension;
import org.testfx.framework.junit5.Start;

import java.util.ArrayList;
import java.util.Optional;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.testfx.util.WaitForAsyncUtils.waitFor;

@ExtendWith(ApplicationExtension.class)
class BranchNameInputDialogTest {
    private Stage ownerStage;

    @AfterEach
    void closeOwnerStage(FxRobot robot) {
        if (ownerStage != null) {
            robot.interact(ownerStage::close);
        }
    }

    @Start
    void start(Stage stage) {
        ownerStage = stage;
        stage.setScene(new Scene(new Pane()));
        stage.show();
    }

    @Test
    void keepsConfiguredCoordinatesWhenClosedWithOwner(FxRobot robot) throws Exception {
        ArrayList<RepositoryInfo> repositories = new ArrayList<>();
        repositories.add(new RepositoryInfo(true, "sample-repository"));

        AppConfig appConfig = new AppConfig(null);
        WindowRectangle configuredRectangle = new WindowRectangle(180, 140, 460, 320);
        appConfig.setWindowRectangle(BranchNameInputDialog.WINDOW_NAME,
                configuredRectangle.x(), configuredRectangle.y(),
                configuredRectangle.width(), configuredRectangle.height());

        BranchNameInputDialog dialog = new BranchNameInputDialog(repositories, appConfig, ownerStage);
        robot.interact(dialog::show);
        waitFor(10, TimeUnit.SECONDS, dialog::isShowing);

        Stage dialogStage = (Stage) dialog.getWindow();
        assertEquals(ownerStage, dialogStage.getOwner());
        waitFor(10, TimeUnit.SECONDS, () ->
                Math.abs(dialogStage.getX() - configuredRectangle.x()) < 1
                        && Math.abs(dialogStage.getY() - configuredRectangle.y()) < 1);
        assertEquals(configuredRectangle.x(), dialogStage.getX());
        assertEquals(configuredRectangle.y(), dialogStage.getY());
        robot.targetWindow(dialogStage);
        Node cancelButton = robot.from(dialogStage.getScene().getRoot())
                .lookup("#cancel-button")
                .query();
        robot.clickOn(cancelButton);
        waitFor(10, TimeUnit.SECONDS, () -> !dialog.isShowing());

        WindowRectangle savedRectangle = appConfig.getWindowRectangle(BranchNameInputDialog.WINDOW_NAME);
        assertNotNull(savedRectangle);
        assertEquals(configuredRectangle.x(), savedRectangle.x());
        assertEquals(configuredRectangle.y(), savedRectangle.y());
    }

    @Test
    void focusesBranchNameFieldAndAcceptsImmediateTyping(FxRobot robot) throws Exception {
        ArrayList<RepositoryInfo> repositories = new ArrayList<>();
        repositories.add(new RepositoryInfo(true, "sample-repository"));

        AppConfig appConfig = new AppConfig(null);
        BranchNameInputDialog dialog = new BranchNameInputDialog(repositories, appConfig, ownerStage);
        robot.interact(dialog::show);
        waitFor(10, TimeUnit.SECONDS, dialog::isShowing);

        Stage dialogStage = (Stage) dialog.getWindow();
        TextField branchNameInput = robot.from(dialogStage.getScene().getRoot())
                .lookup(".text-field")
                .queryAs(TextField.class);
        waitFor(5, TimeUnit.SECONDS, () -> branchNameInput.isFocused()
                && dialogStage.getScene().getFocusOwner() == branchNameInput);
        assertSame(branchNameInput, dialogStage.getScene().getFocusOwner());
        assertTrue(branchNameInput.isFocused());

        robot.write("feature/test-branch");
        assertEquals("feature/test-branch", branchNameInput.getText());

        robot.targetWindow(dialogStage);
        Node cancelButton = robot.from(dialogStage.getScene().getRoot())
                .lookup("#cancel-button")
                .query();
        robot.clickOn(cancelButton);
        waitFor(10, TimeUnit.SECONDS, () -> !dialog.isShowing());
    }

    @Test
    void focusesBranchNameFieldOnShowAndWaitWithCandidates(FxRobot robot) throws Exception {
        RepositoryInfo checkedRepository = new RepositoryInfo(true, "checked-repository");
        RepositoryInfo uncheckedRepository = new RepositoryInfo(false, "unchecked-repository");
        uncheckedRepository.setChecked("Branch", false);
        BranchInfo uncheckedBranchInfo = new BranchInfo("unchecked-repository");
        uncheckedBranchInfo.getOtherBranchList().add("feature/candidate");
        uncheckedRepository.setBranchInfo(uncheckedBranchInfo);

        ArrayList<RepositoryInfo> repositories = new ArrayList<>();
        repositories.add(checkedRepository);
        repositories.add(uncheckedRepository);

        AppConfig appConfig = new AppConfig(null);
        BranchNameInputDialog dialog = new BranchNameInputDialog(repositories, appConfig, ownerStage);
        CompletableFuture<Optional<String>> resultFuture = new CompletableFuture<>();
        Platform.runLater(() -> resultFuture.complete(dialog.showAndWait()));
        waitFor(10, TimeUnit.SECONDS, dialog::isShowing);

        Stage dialogStage = (Stage) dialog.getWindow();
        TextField branchNameInput = robot.from(dialogStage.getScene().getRoot())
                .lookup(".text-field")
                .queryAs(TextField.class);
        waitFor(5, TimeUnit.SECONDS, () -> branchNameInput.isFocused()
                && dialogStage.getScene().getFocusOwner() == branchNameInput);
        assertSame(branchNameInput, dialogStage.getScene().getFocusOwner());
        assertTrue(branchNameInput.isFocused());

        robot.write("feature/typed");
        assertEquals("feature/typed", branchNameInput.getText());

        robot.targetWindow(dialogStage);
        Node cancelButton = robot.from(dialogStage.getScene().getRoot())
                .lookup("#cancel-button")
                .query();
        robot.clickOn(cancelButton);
        waitFor(10, TimeUnit.SECONDS, () -> !dialog.isShowing());
        assertTrue(resultFuture.get(5, TimeUnit.SECONDS).isEmpty());
    }
}
