package com.slmails.jeisi;

import javafx.scene.control.ButtonType;
import javafx.scene.control.Dialog;
import javafx.scene.control.Label;
import javafx.scene.control.TextField;
import javafx.scene.layout.VBox;
import org.controlsfx.control.textfield.AutoCompletionBinding;
import org.controlsfx.control.textfield.TextFields;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.TreeSet;

public final class BranchNameInputDialog {
    private final ArrayList<RepositoryInfo> repositories;

    public BranchNameInputDialog(ArrayList<RepositoryInfo> repositories) {
        this.repositories = new ArrayList<>(repositories);
    }

    public Optional<String> showAndWait() {
        Dialog<String> dialog = new Dialog<>();
        dialog.setTitle("Branch name");
        dialog.setHeaderText("Enter a branch name");
        dialog.setResizable(true);
        dialog.getDialogPane().getButtonTypes().addAll(ButtonType.OK, ButtonType.CANCEL);

        List<String> candidates = findCandidates(repositories);
        TextField branchNameInput = new TextField();
        branchNameInput.setPromptText("Branch name");
        AutoCompletionBinding<String> autoCompletion = TextFields.bindAutoCompletion(
                branchNameInput, candidates);
        dialog.getDialogPane().setContent(new VBox(8, new Label("Branch name:"), branchNameInput));
        dialog.setResultConverter(button -> button == ButtonType.OK ? branchNameInput.getText() : null);
        //dialog.setOnHidden(event -> autoCompletion.dispose());
        return dialog.showAndWait();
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
