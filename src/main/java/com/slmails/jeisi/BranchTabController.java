package com.slmails.jeisi;

import com.slmails.jeisi.branch.BranchInfo;
import com.slmails.jeisi.branch.BranchNameInputDialog;
import com.slmails.jeisi.branch.BranchSelectionDialog;
import com.slmails.jeisi.branch.BranchSelectionType;
import javafx.application.Platform;
import javafx.beans.property.ReadOnlyStringWrapper;
import javafx.collections.FXCollections;
import javafx.fxml.FXML;
import javafx.scene.control.TableCell;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.scene.control.TextField;
import javafx.stage.Window;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.CompletableFuture;

public class BranchTabController {
    @FXML private TableView<BranchInfo> branchTable;
    @FXML private TableColumn<BranchInfo, String> branchRepositoryColumn;
    @FXML private TableColumn<BranchInfo, String> currentBranchColumn;
    @FXML private TextField branchFilterTextField;

    private final Set<String> runningBranchRepositories = new HashSet<>();
    private final ArrayList<BranchInfo> branchInfoList = new ArrayList<>();
    private MainWindowController mainController;
    private boolean branchInfoLoaded;
    private long branchGeneration;

    @FXML
    private void initialize() {
        branchRepositoryColumn.setCellValueFactory(cell -> new ReadOnlyStringWrapper(cell.getValue().getRepository()));
        branchRepositoryColumn.setCellFactory(column -> new TableCell<>() {
            @Override protected void updateItem(String value, boolean empty) {
                super.updateItem(value, empty);
                setText(empty ? null : value);
                setStyle(!empty && value != null && runningBranchRepositories.contains(value)
                        ? "-fx-text-fill: #d9a400;" : "-fx-text-fill: black;");
            }
        });
        currentBranchColumn.setCellValueFactory(cell -> new ReadOnlyStringWrapper(cell.getValue().getCurrentBranch()));
        branchFilterTextField.textProperty().addListener(
                (observable, oldValue, newValue) -> updateBranchColumnVisibility());
        branchTable.setItems(FXCollections.observableArrayList(branchInfoList));
        branchTable.setPlaceholder(new javafx.scene.control.Label("Branch information will appear here"));
    }

    void configure(MainWindowController mainController) {
        this.mainController = mainController;
    }

    TableView<BranchInfo> getBranchTable() {
        return branchTable;
    }

    void repositoriesChanged() {
        branchInfoLoaded = false;
        branchGeneration++;
        branchInfoList.clear();
        runningBranchRepositories.clear();
        showCheckedBranches();
    }

    void refreshActiveView() {
        showCheckedBranches();
    }

    void onTabSelected() {
        loadBranchesIfNeeded();
    }

    private void loadBranchesIfNeeded() {
        if (branchInfoLoaded) return;
        branchInfoLoaded = true;
        long generation = branchGeneration;
        for (RepositoryInfo repository : mainController.getRepositoriesList()) {
            if (!repository.isChecked("Branch")) continue;
            String repositoryName = repository.getDirectory();
            Path directory = mainController.getSelectedDirectory().resolve(repositoryName).normalize();
            runningBranchRepositories.add(repositoryName);
            branchTable.refresh();
            mainController.getGitThread().execute(directory, List.of("git", "branch", "-a"))
                    .whenComplete((result, error) -> Platform.runLater(() -> {
                        if (generation != branchGeneration) return;
                        runningBranchRepositories.remove(repositoryName);
                        if (error == null && result.exitCode() == 0) {
                            BranchInfo info = new BranchInfo(repositoryName);
                            for (String line : result.output().split("\\R")) {
                                if (line.matches("  .* -> .*")) continue;
                                if (line.startsWith("* ")) {
                                    info.setCurrentBranch(line.substring(2));
                                } else if (line.startsWith("  remotes/")) {
                                    info.getRemoteBranchList().add(line.substring(2));
                                } else if (line.startsWith("  ")) {
                                    info.getOtherBranchList().add(line.substring(2));
                                }
                            }
                            for (RepositoryInfo repositoryInfo : mainController.getRepositoriesList()) {
                                if (repositoryInfo.getDirectory().equals(repositoryName)) {
                                    repositoryInfo.setBranchInfo(info);
                                    break;
                                }
                            }
                            branchInfoList.removeIf(existing -> existing.getRepository().equals(repositoryName));
                            branchInfoList.add(info);
                        } else {
                            mainController.showMessage("Git branch failed", repositoryName + ":\n" +
                                    (error == null ? result.output() : error.getMessage()));
                        }
                        if (mainController.isBranchPaneSelected()) showCheckedBranches();
                        else branchTable.refresh();
                    }));
        }
        if (mainController.isBranchPaneSelected()) showCheckedBranches();
    }

    @FXML
    private void refreshBranches() {
        branchInfoLoaded = false;
        branchGeneration++;
        runningBranchRepositories.clear();
        showCheckedBranches();
        loadBranchesIfNeeded();
    }

    @FXML
    private void checkoutNewBranch() {
        Optional<String> branchName = new BranchNameInputDialog(mainController.getRepositoriesList(),
                mainController.getAppConfig(), getOwner()).showAndWait();
        if (branchName.isEmpty() || branchName.get().isBlank()) return;

        String name = branchName.get();
        List<CompletableFuture<GitThread.GitResult>> commands = new ArrayList<>();
        for (RepositoryInfo repository : mainController.getRepositoriesList()) {
            if (!repository.isChecked("Branch")) continue;
            Path directory = mainController.getSelectedDirectory().resolve(repository.getDirectory()).normalize();
            commands.add(mainController.getGitThread().execute(directory, List.of("git", "checkout", "-b", name))
                    .whenComplete((result, error) -> Platform.runLater(() -> {
                        if (error != null || result.exitCode() != 0) {
                            mainController.showMessage("Git checkout -b failed", repository.getDirectory() + ":\n" +
                                    (error == null ? result.output() : error.getMessage()));
                        }
                    })));
        }
        refreshAfter(commands);
    }

    @FXML
    private void checkoutBranch() {
        Optional<String> branchName = new BranchSelectionDialog(mainController.getRepositoriesList(),
                BranchSelectionType.CHANGE, mainController.getAppConfig(), getOwner()).showAndWait();
        if (branchName.isEmpty()) return;

        String name = branchName.get();
        List<CompletableFuture<GitThread.GitResult>> commands = new ArrayList<>();
        for (RepositoryInfo repository : mainController.getRepositoriesList()) {
            if (!repository.isChecked("Branch")) continue;
            Path directory = mainController.getSelectedDirectory().resolve(repository.getDirectory()).normalize();
            commands.add(mainController.getGitThread().execute(directory, List.of("git", "checkout", name))
                    .whenComplete((result, error) -> Platform.runLater(() -> {
                        if (error != null || result.exitCode() != 0) {
                            mainController.showMessage("Git checkout failed", repository.getDirectory() + ":\n" +
                                    (error == null ? result.output() : error.getMessage()));
                        }
                    })));
        }
        refreshAfter(commands);
    }

    void checkoutNewBranchFromMenu() {
        checkoutNewBranch();
    }

    void checkoutBranchFromMenu() {
        checkoutBranch();
    }

    void deleteLocalBranchFromMenu() {
        Optional<String> branchName = new BranchSelectionDialog(mainController.getRepositoriesList(),
                BranchSelectionType.DELETE_LOCAL, mainController.getAppConfig(), getOwner()).showAndWait();
        if (branchName.isEmpty()) return;

        String name = branchName.get();
        List<CompletableFuture<GitThread.GitResult>> commands = new ArrayList<>();
        for (RepositoryInfo repository : mainController.getRepositoriesList()) {
            if (!repository.isChecked("Branch")) continue;
            Path directory = mainController.getSelectedDirectory().resolve(repository.getDirectory()).normalize();
            commands.add(mainController.getGitThread().execute(directory, List.of("git", "branch", "-d", name))
                    .whenComplete((result, error) -> Platform.runLater(() -> {
                        if (error != null || result.exitCode() != 0) {
                            mainController.showMessage("Git branch -d failed", repository.getDirectory() + ":\n" +
                                    (error == null ? result.output() : error.getMessage()));
                        }
                    })));
        }
        refreshAfter(commands);
    }

    private Window getOwner() {
        return branchTable.getScene() == null ? null : branchTable.getScene().getWindow();
    }

    private void refreshAfter(List<CompletableFuture<GitThread.GitResult>> commands) {
        if (!commands.isEmpty()) {
            CompletableFuture.allOf(commands.toArray(CompletableFuture[]::new))
                    .whenComplete((ignored, error) -> Platform.runLater(this::refreshBranches));
        }
    }

    private void showCheckedBranches() {
        if (branchTable == null || mainController == null) return;
        Map<String, BranchInfo> cachedBranches = new HashMap<>();
        for (BranchInfo info : branchInfoList) cachedBranches.put(info.getRepository(), info);
        ArrayList<BranchInfo> visibleBranches = new ArrayList<>();
        for (RepositoryInfo repository : mainController.getRepositoriesList()) {
            if (!repository.isChecked("Branch")) continue;
            BranchInfo info = cachedBranches.get(repository.getDirectory());
            if (info != null) visibleBranches.add(info);
        }
        rebuildBranchColumns(visibleBranches);
        branchTable.setItems(FXCollections.observableArrayList(visibleBranches));
        if (!branchTable.getSortOrder().isEmpty()) branchTable.sort();
        branchTable.refresh();
    }

    private void rebuildBranchColumns(List<BranchInfo> infos) {
        while (branchTable.getColumns().size() > 2) branchTable.getColumns().remove(2);
        java.util.TreeSet<String> localBranches = new java.util.TreeSet<>();
        java.util.TreeSet<String> remoteBranches = new java.util.TreeSet<>();
        for (BranchInfo info : infos) {
            localBranches.addAll(info.getOtherBranchList());
            remoteBranches.addAll(info.getRemoteBranchList());
        }
        for (String branch : localBranches) addBranchColumn(branch);
        for (String branch : remoteBranches) addBranchColumn(branch);
        updateBranchColumnVisibility();
    }

    private void updateBranchColumnVisibility() {
        if (branchTable == null || branchFilterTextField == null) return;
        String filter = branchFilterTextField.getText();
        if (filter == null) filter = "";
        for (int index = 2; index < branchTable.getColumns().size(); index++) {
            TableColumn<BranchInfo, ?> column = branchTable.getColumns().get(index);
            String branch = (String) column.getUserData();
            column.setVisible(filter.isEmpty() || branch.contains(filter));
        }
    }

    private void addBranchColumn(String branch) {
        TableColumn<BranchInfo, String> column = new TableColumn<>("Branch");
        column.setPrefWidth(120);
        column.setUserData(branch);
        column.setCellValueFactory(cell -> {
            BranchInfo info = cell.getValue();
            boolean present = info.getOtherBranchList().contains(branch) || info.getRemoteBranchList().contains(branch);
            return new ReadOnlyStringWrapper(present ? branch : "");
        });
        branchTable.getColumns().add(column);
    }
}
