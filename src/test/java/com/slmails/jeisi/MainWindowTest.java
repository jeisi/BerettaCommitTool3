package com.slmails.jeisi;

import javafx.fxml.FXMLLoader;
import javafx.scene.Scene;
import javafx.stage.Stage;
import org.junit.jupiter.api.Test;
import org.testfx.framework.junit5.ApplicationExtension;
import org.testfx.framework.junit5.Start;
import org.junit.jupiter.api.extension.ExtendWith;

import java.io.IOException;

import static org.testfx.api.FxAssert.verifyThat;
import static org.testfx.matcher.control.LabeledMatchers.hasText;

@ExtendWith(ApplicationExtension.class)
class MainWindowTest {
    @Start
    void start(Stage stage) throws IOException {
        FXMLLoader loader = new FXMLLoader(App.class.getResource("/com/slmails/jeisi/main-window.fxml"));
        stage.setScene(new Scene(loader.load(), 1000, 650));
        stage.show();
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
}
