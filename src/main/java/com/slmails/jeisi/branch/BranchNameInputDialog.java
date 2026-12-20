package com.slmails.jeisi.branch;

import com.slmails.jeisi.AppConfig;
import com.slmails.jeisi.RepositoryInfo;
import com.slmails.jeisi.WindowRectangle;
import javafx.application.Platform;
import javafx.scene.control.ButtonType;
import javafx.scene.control.Dialog;
import javafx.scene.control.Label;
import javafx.scene.control.TextField;
import javafx.scene.layout.VBox;
import javafx.stage.Stage;
import javafx.stage.Window;
import org.controlsfx.control.textfield.AutoCompletionBinding;
import org.controlsfx.control.textfield.TextFields;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.TreeSet;

public final class BranchNameInputDialog {
    static final String WINDOW_NAME = "BranchNameInputDialog";

    private final ArrayList<RepositoryInfo> repositories;
    private final AppConfig appConfig;
    private final Window owner;
    private Dialog<String> activeDialog;

    public BranchNameInputDialog(ArrayList<RepositoryInfo> repositories, AppConfig appConfig, Window owner) {
        this.repositories = new ArrayList<>(repositories);
        this.appConfig = appConfig;
        this.owner = owner;
    }

    public Optional<String> showAndWait() {
        return createDialog().showAndWait();
    }

    /** Opens the dialog without blocking the calling code. */
    public void show() {
        createDialog().show();
    }

    boolean isShowing() {
        return activeDialog != null && activeDialog.isShowing();
    }

    Window getWindow() {
        return activeDialog.getDialogPane().getScene().getWindow();
    }

    private Dialog<String> createDialog() {
        Dialog<String> dialog = new Dialog<>();
        activeDialog = dialog;
        if (owner == null) {
            throw new IllegalArgumentException("owner must not be null");
        }
        dialog.initOwner(owner);
        dialog.setTitle("Create branch");
        dialog.setHeaderText("ブランチの作成");
        dialog.setResizable(true);
        dialog.getDialogPane().getButtonTypes().addAll(ButtonType.OK, ButtonType.CANCEL);
        dialog.getDialogPane().lookupButton(ButtonType.CANCEL).setId("cancel-button");

        List<String> candidates = findCandidates(repositories);
        TextField branchNameInput = new TextField();
        branchNameInput.setPromptText("Branch name");
        AutoCompletionBinding<String> autoCompletion = TextFields.bindAutoCompletion(
                branchNameInput, candidates);
        dialog.getDialogPane().setContent(new VBox(8, new Label("Branch name:"), branchNameInput));
        dialog.setOnShown(event -> Platform.runLater(branchNameInput::requestFocus));
        dialog.setResultConverter(button -> button == ButtonType.OK ? branchNameInput.getText() : null);

        WindowRectangle rectangle = appConfig.getWindowRectangle(WINDOW_NAME);
        if (rectangle != null) {
            dialog.setX(rectangle.x());
            dialog.setY(rectangle.y());
            dialog.setWidth(rectangle.width());
            dialog.setHeight(rectangle.height());
        }
        dialog.setOnHiding(event -> {
            autoCompletion.dispose();
            Window window = dialog.getDialogPane().getScene().getWindow();
            if (window instanceof Stage stage) {
                appConfig.setWindowRectangle(WINDOW_NAME,
                        stage.getX(), stage.getY(), stage.getWidth(), stage.getHeight());
            }
        });

        return dialog;
    }

    private static List<String> findCandidates(ArrayList<RepositoryInfo> repositories) {
        TreeSet<String> existingInCheckedRepositories = new TreeSet<>();
        TreeSet<String> existingInUncheckedRepositories = new TreeSet<>();
        for (RepositoryInfo repository : repositories) {
            BranchInfo branchInfo = repository.getBranchInfo();
            if (branchInfo == null) continue;
            List<String> branchNames = new ArrayList<>();
            if (!branchInfo.getCurrentBranch().isBlank()) {
                branchNames.add(branchInfo.getCurrentBranch());
            }
            branchNames.addAll(branchInfo.getOtherBranchList());
            branchNames.addAll(branchInfo.getRemoteBranchList());
            if (repository.isChecked("Branch")) {
                existingInCheckedRepositories.addAll(branchNames);
            } else {
                existingInUncheckedRepositories.addAll(branchNames);
            }
        }
        existingInUncheckedRepositories.removeAll(existingInCheckedRepositories);
        return List.copyOf(existingInUncheckedRepositories);
    }

}
