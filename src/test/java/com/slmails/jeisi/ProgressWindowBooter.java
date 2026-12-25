package com.slmails.jeisi;

import com.slmails.jeisi.progress.ProgressModel;
import com.slmails.jeisi.progress.ProgressWindow;
import javafx.animation.KeyFrame;
import javafx.animation.Timeline;
import javafx.scene.Scene;
import javafx.scene.layout.Pane;
import javafx.stage.Stage;
import javafx.stage.WindowEvent;
import javafx.util.Duration;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.testfx.api.FxRobot;
import org.testfx.framework.junit5.ApplicationExtension;
import org.testfx.framework.junit5.Start;

@ExtendWith(ApplicationExtension.class)
class ProgressWindowBooter {
    private Stage ownerStage;

    @Start
    void start(Stage stage) {
        ownerStage = stage;
        stage.setTitle("ProgressWindow owner");
        stage.setScene(new Scene(new Pane(), 320, 180));
        stage.show();
    }

    @Test
    void displaysProgressWindowAndSimulatesWork(FxRobot robot) {
        ProgressWindow[] window = new ProgressWindow[1];
        robot.interact(() -> {
            ProgressWindow progressWindow = new ProgressWindow(new AppConfig(null), ownerStage);
            window[0] = progressWindow;
            ProgressModel first = new ProgressModel(12, "Indexing files");
            ProgressModel second = new ProgressModel(8, "Checking repositories");
            progressWindow.getItems().addAll(first, second);

            int[] completed = {0, 0};
            Timeline work = new Timeline(new KeyFrame(Duration.millis(400), event -> {
                ProgressModel[] models = {first, second};
                for (int index = 0; index < models.length; index++) {
                    ProgressModel model = models[index];
                    if (model.isCancelRequested()) {
                        model.setCanceled(true);
                        continue;
                    }
                    if (completed[index] < model.getMaxValue()) {
                        completed[index]++;
                        model.setProgress((double) completed[index] / model.getMaxValue());
                        model.setCountText(completed[index] + " / " + model.getMaxValue());
                    }
                }
            }));
            work.setCycleCount(Timeline.INDEFINITE);
            progressWindow.addEventHandler(WindowEvent.WINDOW_SHOWN, event -> work.playFromStart());
            progressWindow.addEventHandler(WindowEvent.WINDOW_HIDDEN, event -> work.stop());
        });

        robot.interact(window[0]::showAndWait);
    }
}
