package com.slmails.jeisi;

import javafx.application.Platform;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.layout.Pane;
import javafx.stage.Stage;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.io.TempDir;
import org.testfx.api.FxRobot;
import org.testfx.framework.junit5.ApplicationExtension;
import org.testfx.framework.junit5.Start;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.testfx.util.WaitForAsyncUtils.waitFor;

@ExtendWith(ApplicationExtension.class)
class DirectorySelectionDialogTest {
    private Stage ownerStage;

    @Start
    void start(Stage stage) {
        ownerStage = stage;
        stage.setX(100);
        stage.setY(100);
        stage.setScene(new Scene(new Pane(), 800, 600));
        stage.show();
    }

    @AfterEach
    void closeOwnerStage(FxRobot robot) {
        if (ownerStage != null) {
            robot.interact(ownerStage::close);
        }
    }

    @Test
    void putsNewlyChosenDirectoryFirstInAppConfig(FxRobot robot, @TempDir Path tempDir) throws Exception {
        Path existingDir1 = Files.createDirectory(tempDir.resolve("existing-1")).toAbsolutePath().normalize();
        Path existingDir2 = Files.createDirectory(tempDir.resolve("existing-2")).toAbsolutePath().normalize();
        Path selectedDir = Files.createDirectory(tempDir.resolve("selected")).toAbsolutePath().normalize();

        AppConfig appConfig = new AppConfig(null);
        appConfig.setRegisteredDirectories(List.of(existingDir1, existingDir2));

        AtomicBoolean chooserCalled = new AtomicBoolean();
        DirectorySelectionDialog dialog = new DirectorySelectionDialog(appConfig, ownerStage, (owner, initial) -> {
            chooserCalled.set(true);
            return selectedDir.toFile();
        });
        CompletableFuture<Optional<Path>> resultFuture = new CompletableFuture<>();
        Platform.runLater(() -> {
            try {
                resultFuture.complete(dialog.showAndWait());
            } catch (Throwable throwable) {
                resultFuture.completeExceptionally(throwable);
            }
        });

        waitFor(10, TimeUnit.SECONDS, () -> robot.listWindows().stream()
                .anyMatch(window -> window != ownerStage && window.isShowing()));
        Stage dialogStage = (Stage) robot.listWindows().stream()
                .filter(window -> window != ownerStage && window.isShowing())
                .findFirst()
                .orElseThrow();

        robot.targetWindow(dialogStage);
        Button newButton = robot.from(dialogStage.getScene().getRoot()).lookup("新規").queryButton();
        waitFor(5, TimeUnit.SECONDS, () -> newButton.getWidth() > 0 && newButton.getHeight() > 0);
        robot.clickOn(newButton);

        waitFor(5, TimeUnit.SECONDS, chooserCalled::get);
        assertTrue(chooserCalled.get());
        Optional<Path> result = resultFuture.get(10, TimeUnit.SECONDS);
        assertEquals(Optional.of(selectedDir), result);
        assertEquals(List.of(selectedDir, existingDir1, existingDir2), appConfig.getRegisteredDirectories());
    }
}
