package com.slmails.jeisi;

import javafx.stage.Stage;
import org.junit.jupiter.api.Test;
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
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.testfx.api.FxAssert.verifyThat;
import static org.testfx.matcher.control.LabeledMatchers.hasText;

@ExtendWith(ApplicationExtension.class)
class MainWindowTest {
    private MainWindowController controller;

    @Start
    void start(Stage stage) throws IOException {
        Path configFile = Path.of("src/test/sandbox/test-01/.config/BerettaCommitTool3/config.txt")
                .toAbsolutePath().normalize();
        assertTrue(Files.isRegularFile(configFile),
                "Run src/test/sandbox/build-test-01.sh before this test; expected " + configFile);

        App app = new App();
        app.start(stage, new AppConfig(configFile));
        controller = app.getController();
        //controller.getRepositoriesListTable().getSelectionModel().selectAll();
    }

    @Test
    void showsMainWindowActionsAndTabs() {
        verifyThat("Change directory", hasText("Change directory"));
        verifyThat("Refresh all", hasText("Refresh all"));
        verifyThat("commit", hasText("commit"));
        verifyThat("Status", hasText("Status"));
        verifyThat("Sync", hasText("Sync"));
        verifyThat("Branch", hasText("Branch"));
        verifyThat("CharSet", hasText("CharSet"));
    }

    @Test
    void showsExpectedUntrackedFilesFromSandboxConfig() throws Exception {
	// -------------------------------------------------------------------
	// ウィンドウが開いた段階では、全リポジトリの StatusInfo の情報が表示されている。
	// -------------------------------------------------------------------
        Set<String> actual = controller.getStatusTable().getItems().stream()
                .map(info -> info.getRepository() + ":" + info.getX() + info.getY() + ":" + info.getFile())
                .collect(Collectors.toSet());
        assertEquals(Set.of(
                "common/all:??:c.txt",
                "common/ue4:??:d.txt",
                "common/ue4:??:e.txt"
        ), actual);


	
    }
}
