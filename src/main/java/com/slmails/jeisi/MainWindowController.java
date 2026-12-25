package com.slmails.jeisi;

import com.slmails.jeisi.branch.BranchInfo;
import com.slmails.jeisi.branch.BranchNameInputDialog;
import com.slmails.jeisi.branch.BranchSelectionDialog;
import com.slmails.jeisi.branch.BranchSelectionType;
import com.slmails.jeisi.progress.ProgressModel;
import com.slmails.jeisi.progress.ProgressWindow;
import javafx.application.Platform;
import javafx.beans.property.ReadOnlyObjectWrapper;
import javafx.beans.property.ReadOnlyStringWrapper;
import javafx.collections.FXCollections;
import javafx.collections.ListChangeListener;
import javafx.fxml.FXML;
import javafx.scene.control.Alert;
import javafx.scene.control.Button;
import javafx.scene.control.CheckBox;
import javafx.scene.control.Label;
import javafx.scene.control.Menu;
import javafx.scene.control.MenuItem;
import javafx.scene.control.SelectionMode;
import javafx.scene.control.TableCell;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.scene.control.TextField;
import javafx.scene.control.Tab;
import javafx.scene.control.TabPane;
import javafx.scene.text.Font;
import javafx.scene.text.FontWeight;
import javafx.stage.Stage;
import javafx.stage.Window;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.Optional;
import java.util.concurrent.CompletableFuture;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public class MainWindowController {
    private static final Set<Character> ADDABLE_STATUS_Y = Set.of('M', 'D', '?', '!');
    private static final Set<Character> RESTORABLE_STATUS_X = Set.of('M', 'A', 'D');

    private enum StatusOperation {
        ADD("git add", "Git add failed", List.of("git", "add"), List.of("git", "add", "-v"), "add "),
        RESTORE_STAGED("git restore --staged", "Git restore failed",
                List.of("git", "restore", "--staged"),
                List.of("git", "restore", "--staged", "--progress"), "Updating files:");

        private final String displayName;
        private final String failureTitle;
        private final List<String> singleCommand;
        private final List<String> multipleCommand;
        private final String progressOutputPrefix;

        StatusOperation(String displayName, String failureTitle, List<String> singleCommand,
                        List<String> multipleCommand, String progressOutputPrefix) {
            this.displayName = displayName;
            this.failureTitle = failureTitle;
            this.singleCommand = singleCommand;
            this.multipleCommand = multipleCommand;
            this.progressOutputPrefix = progressOutputPrefix;
        }
    }

    @FXML private TableView<RepositoryInfo> RepositoriesListTable;
    @FXML private TableColumn<RepositoryInfo, Boolean> checkColumn;
    @FXML private TableColumn<RepositoryInfo, String> repositoryColumn;
    @FXML private TabPane detailsTabPane;
    @FXML private Menu statusMenu;
    @FXML private Menu branchMenu;
    @FXML private MenuItem checkoutNewBranchMenuItem;
    @FXML private MenuItem addStatusMenuItem;
    @FXML private MenuItem restoreStatusMenuItem;
    @FXML private Tab StatusPane;
    @FXML private Button addStatusButton;
    @FXML private Button restoreStatusButton;
    @FXML private TableView<StatusInfo> statusTable;
    @FXML private TableColumn<StatusInfo, String> statusXColumn;
    @FXML private TableColumn<StatusInfo, String> statusYColumn;
    @FXML private TableColumn<StatusInfo, String> statusFileColumn;
    @FXML private TableColumn<StatusInfo, String> statusRepositoryColumn;
    @FXML private Tab BranchPane;
    @FXML private TableView<BranchInfo> branchTable;
    @FXML private TableColumn<BranchInfo, String> branchRepositoryColumn;
    @FXML private TableColumn<BranchInfo, String> currentBranchColumn;
    @FXML private TextField branchFilterTextField;

    private Path selectedDirectory;
    private AppConfig.Settings settings;
    private final AppConfig appConfig;
    private final ArrayList<RepositoryInfo> repositoriesList = new ArrayList<>();
    private final HashMap<String, ArrayList<StatusInfo>> statusInfoMap = new HashMap<>();
    private final Set<String> runningRepositories = new HashSet<>();
    private final Set<String> runningBranchRepositories = new HashSet<>();
    private final ArrayList<BranchInfo> branchInfoList = new ArrayList<>();
    private final GitThread gitThread = new GitThread();
    private boolean statusInfoLoaded;
    private long statusGeneration;
    private boolean branchInfoLoaded;
    private long branchGeneration;

    public MainWindowController() {
        this(new AppConfig());
    }

    MainWindowController(AppConfig appConfig) {
        this.appConfig = appConfig;
    }

    @FXML
    private void initialize() {
        settings = appConfig.load();
        selectedDirectory = settings.currentDirectory();

        checkColumn.setCellValueFactory(cell -> new ReadOnlyObjectWrapper<>(cell.getValue().isChecked(activeTabKey())));
        checkColumn.setCellFactory(column -> new TableCell<>() {
            private final CheckBox checkBox = new CheckBox();
            {
                checkBox.setOnAction(event -> {
                    RepositoryInfo item = getTableRow() == null ? null : getTableRow().getItem();
                    if (item != null) {
                        Tab activeTab = detailsTabPane.getSelectionModel().getSelectedItem();
                        item.setChecked(activeTabKey(), checkBox.isSelected());
                        refreshActiveTabView(activeTab);
                    }
                });
                setStyle("-fx-alignment: CENTER;");
            }
            @Override protected void updateItem(Boolean value, boolean empty) {
                super.updateItem(value, empty);
                RepositoryInfo item = empty || getTableRow() == null ? null : getTableRow().getItem();
                checkBox.setDisable(item == null);
                checkBox.setSelected(item != null && item.isChecked(activeTabKey()));
                setGraphic(empty ? null : checkBox);
            }
        });
        repositoryColumn.setCellValueFactory(cell -> new ReadOnlyStringWrapper(cell.getValue().getDirectory()));
        repositoryColumn.setCellFactory(column -> new TableCell<>() {
            @Override protected void updateItem(String value, boolean empty) {
                super.updateItem(value, empty);
                RepositoryInfo item = empty || getTableRow() == null ? null : getTableRow().getItem();
                ArrayList<StatusInfo> statuses = item == null ? null : statusInfoMap.get(item.getDirectory());
                boolean hasStatuses = statuses != null && !statuses.isEmpty();
                setText(empty || item == null ? null : hasStatuses
                        ? item.getDirectory() + " (" + statuses.size() + ")"
                        : value);
                setFont(Font.font(getFont().getFamily(), hasStatuses ? FontWeight.BOLD : FontWeight.NORMAL,
                        getFont().getSize()));
                setStyle(item != null && runningRepositories.contains(item.getDirectory())
                        ? "-fx-text-fill: #d9a400;" : "-fx-text-fill: black;");
            }
        });
        RepositoriesListTable.getSelectionModel().setSelectionMode(SelectionMode.MULTIPLE);
        statusXColumn.setCellValueFactory(cell -> cell.getValue().xProperty());
        statusYColumn.setCellValueFactory(cell -> cell.getValue().yProperty());
        statusFileColumn.setCellValueFactory(cell -> cell.getValue().fileProperty());
        statusRepositoryColumn.setCellValueFactory(cell -> cell.getValue().repositoryProperty());
        statusXColumn.setCellFactory(column -> centeredStatusCell());
        statusYColumn.setCellFactory(column -> centeredStatusCell());
        statusTable.getSelectionModel().setSelectionMode(SelectionMode.MULTIPLE);
        statusTable.getSelectionModel().getSelectedItems().addListener(
                (ListChangeListener<StatusInfo>) change -> updateStatusActionButtons());
        statusTable.setPlaceholder(new Label("Select a repository to view its status"));
        addStatusButton.managedProperty().bind(addStatusButton.visibleProperty());
        restoreStatusButton.managedProperty().bind(restoreStatusButton.visibleProperty());
        updateStatusActionButtons();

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
        branchFilterTextField.textProperty().addListener((observable, oldValue, newValue) -> updateBranchColumnVisibility());
        branchTable.setItems(FXCollections.observableArrayList(branchInfoList));
        branchTable.setPlaceholder(new Label("Branch information will appear here"));

        detailsTabPane.getSelectionModel().selectedItemProperty().addListener((observable, oldTab, newTab) -> {
            statusMenu.setVisible(newTab == StatusPane);
            branchMenu.setVisible(newTab == BranchPane);
            RepositoriesListTable.refresh();
            refreshActiveTabView(newTab);
            if (newTab == StatusPane) {
                loadStatusesIfNeeded();
            } else if (newTab == BranchPane) {
                loadBranchesIfNeeded();
            }
        });
        branchMenu.setVisible(detailsTabPane.getSelectionModel().getSelectedItem() == BranchPane);
        refreshRepositories();
        if (detailsTabPane.getSelectionModel().getSelectedItem() == StatusPane) {
            loadStatusesIfNeeded();
        }
    }

    private String activeTabKey() {
        Tab selectedTab = detailsTabPane.getSelectionModel().getSelectedItem();
        return selectedTab == null ? "Status" : selectedTab.getText();
    }

    private void refreshActiveTabView(Tab tab) {
        if (tab == StatusPane) {
            showCheckedStatuses();
        } else if (tab == BranchPane) {
            showCheckedBranches();
        }
    }

    Path getSelectedDirectory() {
        return selectedDirectory;
    }

    AppConfig.Settings getSettings() {
        return settings;
    }

    TableView<RepositoryInfo> getRepositoriesListTable() {
        return RepositoriesListTable;
    }

    TableView<StatusInfo> getStatusTable() {
        return statusTable;
    }

    Button getAddStatusButton() {
        return addStatusButton;
    }

    Button getRestoreStatusButton() {
        return restoreStatusButton;
    }

    TableView<BranchInfo> getBranchTable() {
        return branchTable;
    }

    List<Double> getStatusColumnWidths() {
        return statusTable.getColumns().stream().map(TableColumn::getWidth).toList();
    }

    void applyStatusColumnWidths(List<Double> widths) {
        int count = Math.min(widths.size(), statusTable.getColumns().size());
        for (int index = 0; index < count; index++) {
            double width = widths.get(index);
            if (Double.isFinite(width) && width > 0) {
                statusTable.getColumns().get(index).setPrefWidth(width);
            }
        }
    }

    @FXML
    private void chooseDirectory() {
        Window window = RepositoriesListTable.getScene().getWindow();
        Optional<Path> directory = new DirectorySelectionDialog(appConfig, window).showAndWait();
        directory.ifPresent(path -> {
            selectedDirectory = path;
            updateWindowTitle();
            refreshRepositories();
        });
    }

    @FXML
    private void checkSelection() {
        List<RepositoryInfo> selectedRepositories = RepositoriesListTable.getSelectionModel().getSelectedItems();
        for (RepositoryInfo repository : repositoriesList) {
            repository.setChecked(activeTabKey(), selectedRepositories.contains(repository));
        }
        RepositoriesListTable.refresh();
        refreshActiveTabView(detailsTabPane.getSelectionModel().getSelectedItem());
    }

    private void updateWindowTitle() {
        if (RepositoriesListTable.getScene() != null
                && RepositoriesListTable.getScene().getWindow() instanceof Stage stage) {
            stage.setTitle("BerettaCommitTool: " + selectedDirectory);
        }
    }

    @FXML
    private void refreshRepositories() {
        repositoriesList.clear();
        statusInfoMap.clear();
        runningRepositories.clear();
        statusInfoLoaded = false;
        branchInfoLoaded = false;
        branchInfoList.clear();
        runningBranchRepositories.clear();
        branchGeneration++;
        statusGeneration++;
        Path repositoryListFile = selectedDirectory.resolve(".git_repositories.lst");
        try {
            if (Files.exists(repositoryListFile)) {
                for (String directoryName : Files.readAllLines(repositoryListFile)) {
                    if (!directoryName.isBlank()) {
                        repositoriesList.add(new RepositoryInfo(true, directoryName.trim()));
                    }
                }
            } else {
                repositoriesList.add(new RepositoryInfo(true, "."));
            }
            RepositoriesListTable.setItems(FXCollections.observableArrayList(repositoriesList));
            showCheckedBranches();
            if (detailsTabPane.getSelectionModel().getSelectedItem() == StatusPane) {
                loadStatusesIfNeeded();
            } else if (detailsTabPane.getSelectionModel().getSelectedItem() == BranchPane) {
                loadBranchesIfNeeded();
            }
        } catch (Exception exception) {
            RepositoriesListTable.setItems(FXCollections.observableArrayList());
            showMessage("Unable to read repositories", exception.getMessage());
        }
    }

    private void loadBranchesIfNeeded() {
        if (branchInfoLoaded) return;
        branchInfoLoaded = true;
        long generation = branchGeneration;
        for (RepositoryInfo repository : repositoriesList) {
            if (!repository.isChecked("Branch")) continue;
            String repositoryName = repository.getDirectory();
            Path directory = selectedDirectory.resolve(repositoryName).normalize();
            runningBranchRepositories.add(repositoryName);
            branchTable.refresh();
            gitThread.execute(directory, List.of("git", "branch", "-a"))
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
                            for (RepositoryInfo repositoryInfo : repositoriesList) {
                                if (repositoryInfo.getDirectory().equals(repositoryName)) {
                                    repositoryInfo.setBranchInfo(info);
                                    break;
                                }
                            }
                            branchInfoList.removeIf(existing -> existing.getRepository().equals(repositoryName));
                            branchInfoList.add(info);
                        } else {
                            showMessage("Git branch failed", repositoryName + ":\n" +
                                    (error == null ? result.output() : error.getMessage()));
                        }
                        if (detailsTabPane.getSelectionModel().getSelectedItem() == BranchPane) {
                            showCheckedBranches();
                        }
                    }));
        }
        if (detailsTabPane.getSelectionModel().getSelectedItem() == BranchPane) {
            showCheckedBranches();
        }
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
        Window owner = RepositoriesListTable.getScene() == null
                ? null : RepositoriesListTable.getScene().getWindow();
        Optional<String> branchName = new BranchNameInputDialog(repositoriesList, appConfig, owner).showAndWait();
        if (branchName.isEmpty() || branchName.get().isBlank()) return;

        String name = branchName.get();
        List<CompletableFuture<GitThread.GitResult>> commands = new ArrayList<>();
        for (RepositoryInfo repository : repositoriesList) {
            if (!repository.isChecked("Branch")) continue;
            Path directory = selectedDirectory.resolve(repository.getDirectory()).normalize();
            commands.add(gitThread.execute(directory, List.of("git", "checkout", "-b", name))
                    .whenComplete((result, error) -> Platform.runLater(() -> {
                        if (error != null || result.exitCode() != 0) {
                            showMessage("Git checkout -b failed", repository.getDirectory() + ":\n" +
                                    (error == null ? result.output() : error.getMessage()));
                        }
                    })));
        }
        if (!commands.isEmpty()) {
            CompletableFuture.allOf(commands.toArray(CompletableFuture[]::new))
                    .whenComplete((ignored, error) -> Platform.runLater(this::refreshBranches));
        }
    }

    @FXML
    private void checkoutBranch() {
        Window owner = RepositoriesListTable.getScene() == null
                ? null : RepositoriesListTable.getScene().getWindow();
        Optional<String> branchName = new BranchSelectionDialog(
                repositoriesList, BranchSelectionType.CHANGE, appConfig, owner).showAndWait();
        if (branchName.isEmpty()) return;

        String name = branchName.get();
        List<CompletableFuture<GitThread.GitResult>> commands = new ArrayList<>();
        for (RepositoryInfo repository : repositoriesList) {
            if (!repository.isChecked("Branch")) continue;
            Path directory = selectedDirectory.resolve(repository.getDirectory()).normalize();
            commands.add(gitThread.execute(directory, List.of("git", "checkout", name))
                    .whenComplete((result, error) -> Platform.runLater(() -> {
                        if (error != null || result.exitCode() != 0) {
                            showMessage("Git checkout failed", repository.getDirectory() + ":\n" +
                                    (error == null ? result.output() : error.getMessage()));
                        }
                    })));
        }
        if (!commands.isEmpty()) {
            CompletableFuture.allOf(commands.toArray(CompletableFuture[]::new))
                    .whenComplete((ignored, error) -> Platform.runLater(this::refreshBranches));
        }
    }

    @FXML
    private void deleteLocalBranch() {
        Window owner = RepositoriesListTable.getScene() == null
                ? null : RepositoriesListTable.getScene().getWindow();
        Optional<String> branchName = new BranchSelectionDialog(
                repositoriesList, BranchSelectionType.DELETE_LOCAL, appConfig, owner).showAndWait();
        if (branchName.isEmpty()) return;

        String name = branchName.get();
        List<CompletableFuture<GitThread.GitResult>> commands = new ArrayList<>();
        for (RepositoryInfo repository : repositoriesList) {
            if (!repository.isChecked("Branch")) continue;
            Path directory = selectedDirectory.resolve(repository.getDirectory()).normalize();
            commands.add(gitThread.execute(directory, List.of("git", "branch", "-d", name))
                    .whenComplete((result, error) -> Platform.runLater(() -> {
                        if (error != null || result.exitCode() != 0) {
                            showMessage("Git branch -d failed", repository.getDirectory() + ":\n" +
                                    (error == null ? result.output() : error.getMessage()));
                        }
                    })));
        }
        if (!commands.isEmpty()) {
            CompletableFuture.allOf(commands.toArray(CompletableFuture[]::new))
                    .whenComplete((ignored, error) -> Platform.runLater(this::refreshBranches));
        }
    }

    private void showCheckedBranches() {
        if (branchTable == null) return;
        Map<String, BranchInfo> cachedBranches = new HashMap<>();
        for (BranchInfo info : branchInfoList) {
            cachedBranches.put(info.getRepository(), info);
        }
        ArrayList<BranchInfo> visibleBranches = new ArrayList<>();
        for (RepositoryInfo repository : repositoriesList) {
            if (!repository.isChecked("Branch")) continue;
            BranchInfo info = cachedBranches.get(repository.getDirectory());
            if (info != null) visibleBranches.add(info);
        }
        rebuildBranchColumns(visibleBranches);
        branchTable.setItems(FXCollections.observableArrayList(visibleBranches));
        if (!branchTable.getSortOrder().isEmpty()) {
            branchTable.sort();
        }
        branchTable.refresh();
    }

    private void rebuildBranchColumns(List<BranchInfo> infos) {
        if (branchTable == null) return;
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
        for (int i = 2; i < branchTable.getColumns().size(); i++) {
            TableColumn<BranchInfo, ?> column = branchTable.getColumns().get(i);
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

    private void loadStatusesIfNeeded() {
        if (statusInfoLoaded) return;
        statusInfoLoaded = true;
        long generation = statusGeneration;
        statusInfoMap.clear();
        runningRepositories.clear();

        for (RepositoryInfo repository : repositoriesList) {
            String repositoryName = repository.getDirectory();
            Path directory = selectedDirectory.resolve(repositoryName).normalize();
            runningRepositories.add(repositoryName);
            repositoryColumn.getTableView().refresh();
            gitThread.execute(directory, List.of("git", "status", "-s"))
                    .whenComplete((result, error) -> Platform.runLater(() -> {
                        if (generation != statusGeneration) return;
                        runningRepositories.remove(repositoryName);
                        repositoryColumn.getTableView().refresh();
                        ArrayList<StatusInfo> infos = new ArrayList<>();
                        statusInfoMap.put(repositoryName, infos);
                        if (error == null) {
                            if (result.exitCode() == 0) {
                                for (String line : result.output().split("\\R")) {
                                    if (line.length() >= 3) {
                                        infos.add(new StatusInfo(line.charAt(0), line.charAt(1), line.substring(3), repositoryName));
                                    }
                                }
                            } else {
                                showMessage("Git status failed", repositoryName + ":\n" + result.output());
                            }
                        } else {
                            showMessage("Git status failed", repositoryName + ":\n" + error.getMessage());
                        }
                        if (detailsTabPane.getSelectionModel().getSelectedItem() == StatusPane) {
                            showCheckedStatuses();
                        }
                    }));
        }
        if (detailsTabPane.getSelectionModel().getSelectedItem() == StatusPane) {
            showCheckedStatuses();
        }
    }

    @FXML
    private void refreshStatuses() {
        statusInfoLoaded = false;
        statusGeneration++;
        statusInfoMap.clear();
        runningRepositories.clear();
        RepositoriesListTable.refresh();
        showCheckedStatuses();
        loadStatusesIfNeeded();
    }

    private void showCheckedStatuses() {
        ArrayList<StatusInfo> selectedStatuses = new ArrayList<>();
        for (RepositoryInfo repository : repositoriesList) {
            if (!repository.isChecked("Status")) continue;
            ArrayList<StatusInfo> infos = statusInfoMap.get(repository.getDirectory());
            if (infos != null) selectedStatuses.addAll(infos);
        }
        statusTable.setItems(FXCollections.observableArrayList(selectedStatuses));
        updateStatusActionButtons();
    }

    private void updateStatusActionButtons() {
        if (addStatusButton == null || restoreStatusButton == null) return;
        List<StatusInfo> selected = statusTable.getSelectionModel().getSelectedItems();
        boolean hasSelection = !selected.isEmpty();
        boolean canAdd = hasSelection && selected.stream()
                .allMatch(item -> item != null && ADDABLE_STATUS_Y.contains(item.getY()));
        boolean canRestore = hasSelection && selected.stream()
                .allMatch(item -> item != null && RESTORABLE_STATUS_X.contains(item.getX()));
        addStatusButton.setVisible(canAdd);
        restoreStatusButton.setVisible(canRestore);
        addStatusMenuItem.setDisable(!canAdd);
        restoreStatusMenuItem.setDisable(!canRestore);
    }

    private TableCell<StatusInfo, String> centeredStatusCell() {
        TableCell<StatusInfo, String> cell = new TableCell<>() {
            @Override protected void updateItem(String value, boolean empty) {
                super.updateItem(value, empty);
                setText(empty ? null : value);
            }
        };
        cell.getStyleClass().add("status-center-cell");
        return cell;
    }

    @FXML
    private void addSelectedStatus() {
        runSelectedStatusOperation(StatusOperation.ADD);
    }

    @FXML
    private void restoreSelectedStatus() {
        runSelectedStatusOperation(StatusOperation.RESTORE_STAGED);
    }

    private void runSelectedStatusOperation(StatusOperation operation) {
        List<StatusInfo> selected = List.copyOf(statusTable.getSelectionModel().getSelectedItems());
        if (selected.isEmpty()) return;
        if (selected.size() == 1) {
            runStatusOperation(operation, selected.get(0).getRepository(), List.of(selected.get(0)), false, null);
        } else {
            runMultipleStatusOperations(operation, selected);
        }
    }

    private void runMultipleStatusOperations(StatusOperation operation, List<StatusInfo> selected) {
        Map<String, List<StatusInfo>> statusesByRepository = new LinkedHashMap<>();
        for (StatusInfo status : selected) {
            statusesByRepository.computeIfAbsent(status.getRepository(), ignored -> new ArrayList<>()).add(status);
        }

        ProgressWindow progressWindow = new ProgressWindow(appConfig, statusTable.getScene().getWindow());
        progressWindow.setTitle(operation == StatusOperation.ADD
                ? "Adding files to Git index" : "Restoring files from Git index");
        progressWindow.setCancelEnabled(false);
        Map<String, ProgressModel> progressByRepository = new LinkedHashMap<>();
        for (Map.Entry<String, List<StatusInfo>> entry : statusesByRepository.entrySet()) {
            List<StatusInfo> statuses = entry.getValue();
            String title = operation.displayName + " " + statuses.get(0).getFile()
                    + (statuses.size() > 1 ? " ..." : "");
            ProgressModel progress = new ProgressModel(statuses.size(), title);
            progressWindow.getItems().add(progress);
            progressByRepository.put(entry.getKey(), progress);
        }

        progressWindow.show();
        for (Map.Entry<String, List<StatusInfo>> entry : statusesByRepository.entrySet()) {
            String repositoryName = entry.getKey();
            List<StatusInfo> statuses = entry.getValue();
            ProgressModel progress = progressByRepository.get(repositoryName);
            runStatusOperation(operation, repositoryName, statuses, true, progress);
        }
    }

    private void runStatusOperation(StatusOperation operation, String repositoryName, List<StatusInfo> statuses,
                                    boolean showProgress, ProgressModel progress) {
        Path directory = selectedDirectory.resolve(repositoryName).normalize();
        ArrayList<String> command = new ArrayList<>(showProgress
                ? operation.multipleCommand : operation.singleCommand);
        command.add("--");
        statuses.stream().map(StatusInfo::getFile).forEach(command::add);

        int[] completedFiles = {0};
        gitThread.execute(directory, command, outputLine -> {
            if (!showProgress || !outputLine.startsWith(operation.progressOutputPrefix)) return;
            if (operation == StatusOperation.ADD) {
                Platform.runLater(() -> {
                    completedFiles[0] = Math.min(completedFiles[0] + 1, progress.getMaxValue());
                    progress.setCurrentValue(completedFiles[0]);
                });
            } else {
                int currentValue = parseRestoreProgress(outputLine, progress.getMaxValue());
                if (currentValue >= 0) {
                    Platform.runLater(() -> progress.setCurrentValue(currentValue));
                }
            }
        }).whenComplete((result, error) -> Platform.runLater(() -> {
            if (error != null || result.exitCode() != 0) {
                showMessage(operation.failureTitle, repositoryName + ":\n" +
                        (error == null ? result.output() : error.getMessage()));
            }
            if (showProgress) progress.setCurrentValue(progress.getMaxValue());
            updateStatus(directory, repositoryName, statuses);
        }));
    }

    private int parseRestoreProgress(String outputLine, int maxValue) {
        Matcher itemCount = Pattern.compile("\\((\\d+)/(\\d+)\\)").matcher(outputLine);
        if (itemCount.find()) {
            int completed = Integer.parseInt(itemCount.group(1));
            int total = Integer.parseInt(itemCount.group(2));
            if (total > 0) return (int) Math.round((double) completed * maxValue / total);
        }
        Matcher percent = Pattern.compile("(\\d+)%").matcher(outputLine);
        if (percent.find()) {
            int completedPercent = Integer.parseInt(percent.group(1));
            return (int) Math.round((double) completedPercent * maxValue / 100);
        }
        return -1;
    }

    private void updateStatus(Path directory, String repositoryName, List<StatusInfo> statuses) {
        List<String> files = statuses.stream().map(StatusInfo::getFile).distinct().toList();
        ArrayList<String> command = new ArrayList<>(List.of("git", "status", "-s", "--untracked-files=all", "--"));
        command.addAll(files);
        gitThread.execute(directory, command)
                .whenComplete((statusResult, statusError) -> Platform.runLater(() -> {
                    if (statusError != null || statusResult.exitCode() != 0) {
                        showMessage("Git status failed", repositoryName + ":\n" +
                                (statusError == null ? statusResult.output() : statusError.getMessage()));
                        return;
                    }
                    Map<String, StatusInfo> statusesByFile = new HashMap<>();
                    for (StatusInfo status : statuses) statusesByFile.put(status.getFile(), status);
                    Set<String> foundFiles = new HashSet<>();
                    for (String line : statusResult.output().split("\\R")) {
                        if (line.length() >= 3) {
                            String file = line.substring(3);
                            StatusInfo status = statusesByFile.get(file);
                            if (status != null) {
                                status.update(String.valueOf(line.charAt(0)), String.valueOf(line.charAt(1)), file);
                                foundFiles.add(file);
                            }
                        }
                    }
                    List<StatusInfo> cleanStatuses = statuses.stream()
                            .filter(status -> !foundFiles.contains(status.getFile()))
                            .toList();
                    if (!cleanStatuses.isEmpty()) {
                        ArrayList<StatusInfo> cachedStatuses = statusInfoMap.get(repositoryName);
                        if (cachedStatuses != null) cachedStatuses.removeAll(cleanStatuses);
                        statusTable.getItems().removeAll(cleanStatuses);
                        RepositoriesListTable.refresh();    // repositoryColumn の表示件数更新のため。
                    }
                    updateStatusActionButtons();
                }));
    }

    @FXML
    private void commit() {
        long selected = repositoriesList.stream().filter(repository -> repository.isChecked(activeTabKey())).count();
        showMessage("Commit", selected == 0
                ? "Select one or more repositories first."
                : selected + " repository/repositories selected. Commit integration is ready to be added.");
    }

    private void showMessage(String title, String message) {
        Alert alert = new Alert(Alert.AlertType.INFORMATION);
        alert.setTitle(title);
        alert.setHeaderText(null);
        alert.setContentText(message == null ? "An unexpected error occurred." : message);
        alert.showAndWait();
    }
}
