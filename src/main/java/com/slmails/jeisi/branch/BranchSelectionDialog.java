package com.slmails.jeisi.branch;

import com.slmails.jeisi.AppConfig;
import com.slmails.jeisi.RepositoryInfo;
import com.slmails.jeisi.WindowRectangle;
import javafx.collections.FXCollections;
import javafx.collections.transformation.FilteredList;
import javafx.scene.control.ButtonType;
import javafx.scene.control.Button;
import javafx.scene.control.Dialog;
import javafx.scene.control.Label;
import javafx.scene.control.ListCell;
import javafx.scene.control.ListView;
import javafx.scene.control.SelectionMode;
import javafx.scene.control.TextField;
import javafx.scene.layout.HBox;
import javafx.scene.layout.VBox;
import javafx.stage.Stage;
import javafx.stage.Window;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.TreeSet;

public final class BranchSelectionDialog {
    static final String WINDOW_NAME = "BranchSelectionDialog";

    private final ArrayList<RepositoryInfo> repositories;
    private final BranchSelectionType selectionType;
    private final AppConfig appConfig;
    private final Window owner;

    public BranchSelectionDialog(ArrayList<RepositoryInfo> repositories, BranchSelectionType selectionType, AppConfig appConfig, Window owner) {
        this.repositories = new ArrayList<>(repositories);
        this.selectionType = selectionType;
        this.appConfig = appConfig;
        this.owner = owner;
    }

    public Optional<String> showAndWait() {
        return createDialog().showAndWait();
    }

    private Dialog<String> createDialog() {
        if (owner == null) {
            throw new IllegalArgumentException("owner must not be null");
        }

        Dialog<String> dialog = new Dialog<>();
        dialog.initOwner(owner);
        dialog.setTitle("Select branch");
        dialog.setResizable(true);
        dialog.getDialogPane().getButtonTypes().addAll(ButtonType.OK, ButtonType.CANCEL);

        ListView<String> branchList = new ListView<>();
        branchList.setId("branch-list");
        branchList.getSelectionModel().setSelectionMode(SelectionMode.SINGLE);
        FilteredList<String> filteredBranches = new FilteredList<>(
                FXCollections.observableArrayList(findBranches(repositories)));
        branchList.setItems(filteredBranches);

        TextField filterInput = new TextField();
        filterInput.setId("branch-filter");
        filterInput.textProperty().addListener((observable, oldValue, newValue) ->
                filteredBranches.setPredicate(branch -> newValue == null || newValue.isEmpty()
                        || branch.contains(newValue)));

        HBox filterRow = new HBox(8, new Label("filter:"), filterInput);
        HBox.setHgrow(filterInput, javafx.scene.layout.Priority.ALWAYS);
        VBox content = new VBox(8, branchList, filterRow);
        VBox.setVgrow(branchList, javafx.scene.layout.Priority.ALWAYS);
        dialog.getDialogPane().setContent(content);

        Button okButton = (Button) dialog.getDialogPane().lookupButton(ButtonType.OK);
        okButton.setDisable(true);
        branchList.getSelectionModel().selectedItemProperty().addListener((observable, oldValue, newValue) ->
                okButton.setDisable(newValue == null));
        branchList.setCellFactory(listView -> new ListCell<>() {
            {
                setOnMouseClicked(event -> {
                    if (event.getClickCount() == 2 && !isEmpty()) {
                        listView.getSelectionModel().select(getItem());
                        okButton.fire();
                    }
                });
            }

            @Override
            protected void updateItem(String item, boolean empty) {
                super.updateItem(item, empty);
                setText(empty ? null : item);
            }
        });
        dialog.setResultConverter(button -> button == ButtonType.OK
                ? branchList.getSelectionModel().getSelectedItem() : null);

        WindowRectangle rectangle = appConfig.getWindowRectangle(WINDOW_NAME);
        if (rectangle != null) {
            dialog.setX(rectangle.x());
            dialog.setY(rectangle.y());
            dialog.setWidth(rectangle.width());
            dialog.setHeight(rectangle.height());
        } else {
            dialog.setWidth(640);
            dialog.setHeight(480);
        }
        dialog.setOnHiding(event -> {
            Window window = dialog.getDialogPane().getScene().getWindow();
            if (window instanceof Stage stage) {
                appConfig.setWindowRectangle(WINDOW_NAME,
                        stage.getX(), stage.getY(), stage.getWidth(), stage.getHeight());
            }
        });
        return dialog;
    }

    List<String> findBranches(ArrayList<RepositoryInfo> repositories) {
        TreeSet<String> commonBranches = null;
        for (RepositoryInfo repository : repositories) {
            if (!repository.isChecked("Branch")) continue;
            BranchInfo info = repository.getBranchInfo();
            TreeSet<String> repositoryBranches = new TreeSet<>();
            if (info != null) {
                switch (selectionType) {
                    case CHANGE -> {
                        repositoryBranches.addAll(info.getOtherBranchList());
                        for (String remoteBranch : info.getRemoteBranchList()) {
                            repositoryBranches.add(remoteBranch.replaceFirst("^remotes/[^/]+/", ""));
                        }
                        repositoryBranches.remove(info.getCurrentBranch());
                    }
                    case DELETE_LOCAL -> repositoryBranches.addAll(info.getOtherBranchList());
                    case DELETE_REMOTE -> repositoryBranches.addAll(info.getRemoteBranchList());
                }
            }
            if (commonBranches == null) {
                commonBranches = repositoryBranches;
            } else {
                commonBranches.retainAll(repositoryBranches);
            }
        }
        return commonBranches == null ? List.of() : List.copyOf(commonBranches);
    }
}
