package com.slmails.jeisi;

import javafx.scene.control.CheckBox;
import javafx.scene.control.TableRow;
import javafx.stage.Stage;
import org.junit.jupiter.api.Test;
import org.testfx.api.FxRobot;
import org.testfx.framework.junit5.ApplicationExtension;
import org.testfx.framework.junit5.Start;
import org.junit.jupiter.api.extension.ExtendWith;
import org.testfx.util.WaitForAsyncUtils;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Set;
import java.util.concurrent.TimeUnit;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.testfx.util.WaitForAsyncUtils.waitFor;
import static org.testfx.api.FxAssert.verifyThat;
import static org.testfx.matcher.control.LabeledMatchers.hasText;

@ExtendWith(ApplicationExtension.class)
class MainWindowTest {
    private MainWindowController controller;
    private Stage mainStage;

    @Start
    void start(Stage stage) throws Exception {
        mainStage = stage;
        Path sandboxDirectory = Path.of("src/test/sandbox").toAbsolutePath().normalize();
        Process buildSandbox = new ProcessBuilder("bash", "build-test-01.sh")
                .directory(sandboxDirectory.toFile())
                .redirectErrorStream(true)
                .start();
        String buildOutput = new String(buildSandbox.getInputStream().readAllBytes());
        int buildExitCode = buildSandbox.waitFor();
        assertEquals(0, buildExitCode, "build-test-01.sh failed:\n" + buildOutput);

        Path configFile = Path.of("src/test/sandbox/test-01/.config/BerettaCommitTool3/config.txt")
                .toAbsolutePath().normalize();
        assertTrue(Files.isRegularFile(configFile),
                "Run src/test/sandbox/build-test-01.sh before this test; expected " + configFile);

        App app = new App();
        app.start(stage, new AppConfig(configFile));
        stage.toFront();
        stage.requestFocus();
        controller = app.getController();
        //controller.getRepositoriesListTable().getSelectionModel().selectAll();
    }

    @Test
    void showsMainWindowActionsAndTabs(FxRobot robot) throws Exception {
        robot.targetWindow(mainStage);
        verifyThat("Change directory", hasText("Change directory"));
        verifyThat("Refresh", hasText("Refresh"));
        verifyThat("commit", hasText("commit"));
        verifyThat("Status", hasText("Status"));
        verifyThat("Sync", hasText("Sync"));
        verifyThat("Branch", hasText("Branch"));
        verifyThat("CharSet", hasText("CharSet"));
        // Let this fixture's asynchronous Git callbacks finish before the next @Start rebuilds the sandbox.
        waitFor(10, TimeUnit.SECONDS, () -> controller.getStatusTable().getItems().size() == 3);
    }

    @Test
    void showsExpectedUntrackedFilesFromSandboxConfig(FxRobot robot) throws Exception {
	robot.targetWindow(mainStage);
	// --------------------------------------------------------------------------
	// アプリを開いたときは全てのリポジトリにチェックがついている
	// --------------------------------------------------------------------------
        waitFor(10, TimeUnit.SECONDS, () -> controller.getStatusTable().getItems().size() == 3);
        Set<String> actual = statusRows();
        assertEquals(Set.of(
                "common/all:??:c.txt",
                "common/ue4:??:d.txt",
                "common/ue4:??:e.txt"
        ), actual);

	// --------------------------------------------------------------------------
	// "common/ue4" のチェックを外すと、StatusTable に表示されるのは common/all の情報のみとなる
	// --------------------------------------------------------------------------
        TableRow<?> ue4Row = robot.lookup(".table-row-cell").queryAllAs(TableRow.class).stream()
                .filter(row -> row.getItem() instanceof RepositoryInfo repository
                        && repository.getDirectory().equals("common/ue4"))
                .findFirst()
                .orElseThrow();
        CheckBox checkBox = robot.from(ue4Row).lookup(".check-box").query();
        robot.clickOn(checkBox);

        waitFor(10, TimeUnit.SECONDS, () -> statusRows().equals(Set.of("common/all:??:c.txt")));
        assertEquals(Set.of("common/all:??:c.txt"), statusRows());

        // Branch タブを開き、beretta の develop ブランチが読み込まれるまで待つ。
        robot.clickOn("Branch");
        waitFor(10, TimeUnit.SECONDS, () -> controller.getBranchTable().getItems().stream()
                .anyMatch(info -> info.getRepository().equals(".")
                        && info.getOtherBranchList().contains("develop")));

        Path repository = Path.of("src/test/sandbox/test-01/beretta").toAbsolutePath().normalize();
        Process deleteBranch = new ProcessBuilder("git", "branch", "-d", "develop")
                .directory(repository.toFile())
                .redirectErrorStream(true)
                .start();
        String output = new String(deleteBranch.getInputStream().readAllBytes());
        assertEquals(0, deleteBranch.waitFor(), output);

        robot.clickOn("Refresh");
        waitFor(10, TimeUnit.SECONDS, () -> controller.getBranchTable().getItems().stream()
                .filter(info -> info.getRepository().equals("."))
                .noneMatch(info -> info.getOtherBranchList().contains("develop")));
        assertFalse(controller.getBranchTable().getItems().stream()
                .filter(info -> info.getRepository().equals("."))
                .anyMatch(info -> info.getOtherBranchList().contains("develop")));
    }

    private Set<String> statusRows() {
        return controller.getStatusTable().getItems().stream()
                .map(info -> info.getRepository() + ":" + info.getX() + info.getY() + ":" + info.getFile())
                .collect(Collectors.toSet());
    }
}
