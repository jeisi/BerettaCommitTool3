package com.slmails.jeisi.progress;

import com.slmails.jeisi.AppConfig;
import com.slmails.jeisi.WindowRectangle;
import com.slmails.jeisi.UiFontSize;
import javafx.animation.KeyFrame;
import javafx.animation.Timeline;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.ListCell;
import javafx.scene.control.ListView;
import javafx.scene.control.ProgressBar;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;
import javafx.stage.Modality;
import javafx.stage.Stage;
import javafx.stage.Window;
import javafx.util.Duration;

import java.util.Objects;

public final class ProgressWindow extends Stage {
    public static final String WINDOW_NAME = "ProgressWindow";
    private static final long MINIMUM_DISPLAY_NANOS = 1_000_000_000L;

    private final AppConfig appConfig;
    private final ListView<ProgressModel> listView = new ListView<>();
    private final Button cancelButton = new Button("Cancel");
    private final Timeline completionTimer;
    private long shownAtNanos;
    private boolean cancelRequested;

    public ProgressWindow(AppConfig appConfig, Window owner) {
        if (appConfig == null) throw new IllegalArgumentException("appConfig must not be null");
        if (owner == null) throw new IllegalArgumentException("owner must not be null");
        this.appConfig = appConfig;

        initOwner(owner);
        initModality(Modality.NONE);
        setTitle("Progress");
        setResizable(true);
        listView.setId("progress-list-view");
        listView.setCellFactory(view -> new ProgressCell());
        cancelButton.setId("progress-cancel-button");
        cancelButton.setOnAction(event -> requestCancel());

        VBox root = new VBox(10, listView, cancelButton);
        root.setPadding(new Insets(12));
        VBox.setVgrow(listView, Priority.ALWAYS);
        HBox.setHgrow(cancelButton, Priority.NEVER);
        root.setAlignment(Pos.CENTER_RIGHT);
        UiFontSize.apply(root, appConfig);
        setScene(new Scene(root, 520, 360));

        completionTimer = new Timeline(new KeyFrame(Duration.millis(50), event -> closeIfComplete()));
        completionTimer.setCycleCount(Timeline.INDEFINITE);
        setOnShown(event -> {
            shownAtNanos = System.nanoTime();
            completionTimer.playFromStart();
        });
        setOnHidden(event -> {
            completionTimer.stop();
            appConfig.setWindowRectangle(WINDOW_NAME, getX(), getY(), getWidth(), getHeight());
        });

        WindowRectangle rectangle = appConfig.getWindowRectangle(WINDOW_NAME);
        if (rectangle != null) {
            setX(rectangle.x());
            setY(rectangle.y());
            setWidth(rectangle.width());
            setHeight(rectangle.height());
        }
    }

    public ListView<ProgressModel> getListView() {
        return listView;
    }

    public ObservableList<ProgressModel> getItems() {
        return listView.getItems();
    }

    public void setCancelEnabled(boolean enabled) {
        cancelButton.setDisable(!enabled);
    }

    private void requestCancel() {
        if (cancelRequested) return;
        cancelRequested = true;
        cancelButton.setDisable(true);
        for (ProgressModel model : listView.getItems()) {
            model.setCancelRequested(true);
        }
    }

    private void closeIfComplete() {
        if (System.nanoTime() - shownAtNanos < MINIMUM_DISPLAY_NANOS) return;
        for (ProgressModel model : listView.getItems()) {
            if (model.getProgress() < 1.0 && !model.isCanceled()) return;
        }
        close();
    }

    private static final class ProgressCell extends ListCell<ProgressModel> {
        private final Label titleLabel = new Label();
        private final Label countLabel = new Label();
        private final ProgressBar progressBar = new ProgressBar();
        private final HBox progressRow = new HBox(10, countLabel, progressBar);
        private final VBox content = new VBox(5, titleLabel, progressRow);
        private ProgressModel boundModel;

        private ProgressCell() {
            progressBar.setMaxWidth(Double.MAX_VALUE);
            HBox.setHgrow(progressBar, Priority.ALWAYS);
            content.setPadding(new Insets(5, 2, 5, 2));
            progressRow.setAlignment(Pos.CENTER_LEFT);
        }

        @Override
        protected void updateItem(ProgressModel model, boolean empty) {
            super.updateItem(model, empty);
            if (boundModel != null) {
                countLabel.textProperty().unbind();
                progressBar.progressProperty().unbind();
                boundModel = null;
            }
            if (empty || model == null) {
                setGraphic(null);
                return;
            }
            boundModel = model;
            titleLabel.setText(model.getTitle());
            countLabel.textProperty().bind(model.countTextProperty());
            progressBar.progressProperty().bind(model.progressProperty());
            setGraphic(content);
        }
    }
}
