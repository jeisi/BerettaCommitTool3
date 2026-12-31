package com.slmails.jeisi;

import com.slmails.jeisi.branch.BranchInfo;
import com.slmails.jeisi.progress.ProgressModel;
import com.slmails.jeisi.progress.ProgressWindow;
import com.slmails.jeisi.status.CommitDialog;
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
import javafx.scene.control.Alert.AlertType;
import javafx.scene.control.SelectionMode;
import javafx.scene.control.TableCell;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.scene.control.Tab;
import javafx.scene.control.TabPane;
import javafx.stage.Stage;
import javafx.stage.Window;

import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.charset.StandardCharsets;
import java.io.IOException;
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

    private record CommitOutcome(String repository, GitThread.GitResult result, Throwable error) {
    }

    @FXML private TableView<RepositoryInfo> RepositoriesListTable;
    @FXML private TableColumn<RepositoryInfo, Boolean> checkColumn;
    @FXML private TableColumn<RepositoryInfo, String> repositoryColumn;
    @FXML private TabPane detailsTabPane;
    @FXML private Menu statusMenu;
    @FXML private Menu branchMenu;
    @FXML private MenuItem refreshStatusMenuItem;
    @FXML private MenuItem addStatusMenuItem;
    @FXML private MenuItem restoreStatusMenuItem;
    @FXML private MenuItem diffStatusMenuItem;
    @FXML private MenuItem diffCachedStatusMenuItem;
    @FXML private Tab StatusPane;
    @FXML private Button addStatusButton;
    @FXML private Button restoreStatusButton;
    @FXML private Button diffStatusButton;
    @FXML private Button diffCachedStatusButton;
    @FXML private TableView<StatusInfo> statusTable;
    @FXML private TableColumn<StatusInfo, String> statusXColumn;
    @FXML private TableColumn<StatusInfo, String> statusYColumn;
    @FXML private TableColumn<StatusInfo, String> statusFileColumn;
    @FXML private TableColumn<StatusInfo, String> statusRepositoryColumn;
    @FXML private Tab BranchPane;
    @FXML private BranchTabController branchTabContentController;

    private Path selectedDirectory;
    private AppConfig.Settings settings;
    private final AppConfig appConfig;
    private final AppConfig.Settings startupSettings;
    private final ArrayList<RepositoryInfo> repositoriesList = new ArrayList<>();
    private final HashMap<String, ArrayList<StatusInfo>> statusInfoMap = new HashMap<>();
    private final Set<String> runningRepositories = new HashSet<>();
    private final GitThread gitThread;
    private boolean statusInfoLoaded;
    private long statusGeneration;

    public MainWindowController() {
        this(new AppConfig());
    }

    MainWindowController(AppConfig appConfig) {
        this(appConfig, null);
    }

    MainWindowController(AppConfig appConfig, AppConfig.Settings startupSettings) {
        this.appConfig = appConfig;
        this.startupSettings = startupSettings;
        this.gitThread = new GitThread(() -> appConfig.getProgramPath("git"));
    }

    @FXML
    private void initialize() {
        settings = startupSettings == null ? appConfig.load() : startupSettings;
        selectedDirectory = settings.currentDirectory();
        branchTabContentController.configure(this);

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
                String fontWeight = hasStatuses ? "bold" : "normal";
                String textColor = item != null && runningRepositories.contains(item.getDirectory())
                        ? "#d9a400" : "black";
                setStyle("-fx-font-weight: " + fontWeight + "; -fx-text-fill: " + textColor + ";");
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
        diffStatusButton.managedProperty().bind(diffStatusButton.visibleProperty());
        diffCachedStatusButton.managedProperty().bind(diffCachedStatusButton.visibleProperty());
        updateStatusActionButtons();

        detailsTabPane.getSelectionModel().selectedItemProperty().addListener((observable, oldTab, newTab) -> {
            statusMenu.setVisible(newTab == StatusPane);
            branchMenu.setVisible(newTab == BranchPane);
            updateStatusActionButtons();
            RepositoriesListTable.refresh();
            refreshActiveTabView(newTab);
            if (newTab == StatusPane) {
                loadStatusesIfNeeded();
            } else if (newTab == BranchPane) {
                branchTabContentController.onTabSelected();
            }
        });
        branchMenu.setVisible(detailsTabPane.getSelectionModel().getSelectedItem() == BranchPane);
        refreshRepositories();
        if (detailsTabPane.getSelectionModel().getSelectedItem() == StatusPane) {
            loadStatusesIfNeeded();
        }
    }

    @FXML
    private void showPreferences() {
        Window owner = RepositoriesListTable.getScene().getWindow();
        new PreferenceDialog(appConfig, owner).showAndWait().ifPresent(preferences -> {
            appConfig.setPreferences(preferences);
            applyFontSize(preferences.fontSize());
            updateStatusActionButtons();
            try {
                appConfig.save(selectedDirectory, getStatusColumnWidths());
            } catch (IOException exception) {
                Alert alert = new Alert(AlertType.ERROR);
                alert.initOwner(owner);
                alert.setTitle("Unable to save preferences");
                alert.setHeaderText(null);
                alert.setContentText(exception.getMessage());
                UiFontSize.apply(alert.getDialogPane(), appConfig);
                alert.showAndWait();
            }
        });
    }

    void applyFontSize(Double fontSize) {
        if (RepositoriesListTable == null || RepositoriesListTable.getScene() == null) return;
        UiFontSize.apply(RepositoriesListTable.getScene().getRoot(), fontSize);
    }

    private String activeTabKey() {
        Tab selectedTab = detailsTabPane.getSelectionModel().getSelectedItem();
        return selectedTab == null ? "Status" : selectedTab.getText();
    }

    private void refreshActiveTabView(Tab tab) {
        if (tab == StatusPane) {
            showCheckedStatuses();
        } else if (tab == BranchPane) {
            branchTabContentController.refreshActiveView();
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
        return branchTabContentController.getBranchTable();
    }

    ArrayList<RepositoryInfo> getRepositoriesList() { return repositoriesList; }

    AppConfig getAppConfig() { return appConfig; }

    GitThread getGitThread() { return gitThread; }

    boolean isBranchPaneSelected() {
        return detailsTabPane.getSelectionModel().getSelectedItem() == BranchPane;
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
        branchTabContentController.repositoriesChanged();
        statusGeneration++;
        Path repositoryListFile = selectedDirectory.resolve(".git_repositories.lst");
        try {
            if (Files.exists(repositoryListFile)) {
                for (String directoryName : Files.readAllLines(repositoryListFile)) {
                    if (!directoryName.isBlank()) {
                        repositoriesList.add(new RepositoryInfo(true, directoryName.trim(), selectedDirectory));
                    }
                }
            } else {
                repositoriesList.add(new RepositoryInfo(true, ".", selectedDirectory));
            }
            RepositoriesListTable.setItems(FXCollections.observableArrayList(repositoriesList));
            if (detailsTabPane.getSelectionModel().getSelectedItem() == StatusPane) {
                loadStatusesIfNeeded();
            } else if (detailsTabPane.getSelectionModel().getSelectedItem() == BranchPane) {
                branchTabContentController.onTabSelected();
            }
        } catch (Exception exception) {
            RepositoriesListTable.setItems(FXCollections.observableArrayList());
            showMessage("Unable to read repositories", exception.getMessage());
        }
    }

    @FXML
    private void checkoutNewBranch() {
        branchTabContentController.checkoutNewBranchFromMenu();
    }

    @FXML
    private void checkoutBranch() {
        branchTabContentController.checkoutBranchFromMenu();
    }

    @FXML
    private void deleteLocalBranch() {
        branchTabContentController.deleteLocalBranchFromMenu();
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
        if (addStatusButton == null || restoreStatusButton == null || diffStatusButton == null
                || diffCachedStatusButton == null) return;
        boolean statusTabActive = detailsTabPane.getSelectionModel().getSelectedItem() == StatusPane;
        List<StatusInfo> selected = statusTable.getSelectionModel().getSelectedItems();
        boolean hasSelection = statusTabActive && !selected.isEmpty();
        boolean canAdd = hasSelection && selected.stream()
                .allMatch(item -> item != null && ADDABLE_STATUS_Y.contains(item.getY()));
        boolean canRestore = hasSelection && selected.stream()
                .allMatch(item -> item != null && RESTORABLE_STATUS_X.contains(item.getX()));
        boolean canDiff = canDiffSelectedStatus(statusTabActive, selected, appConfig.getPreferences().diffTool());
        boolean canDiffCached = canDiffCachedSelectedStatus(
                statusTabActive, selected, appConfig.getPreferences().diffTool());
        addStatusButton.setVisible(canAdd);
        restoreStatusButton.setVisible(canRestore);
        diffStatusButton.setVisible(canDiff);
        diffCachedStatusButton.setVisible(canDiffCached);
        addStatusMenuItem.setDisable(!canAdd);
        restoreStatusMenuItem.setDisable(!canRestore);
        diffStatusMenuItem.setDisable(!canDiff);
        diffCachedStatusMenuItem.setDisable(!canDiffCached);
        refreshStatusMenuItem.setDisable(!statusTabActive);
    }

    static boolean canDiffSelectedStatus(boolean statusTabActive, List<StatusInfo> selected, String diffTool) {
        if (diffTool == null || diffTool.isBlank()) return false;
        if (!statusTabActive || selected == null || selected.size() != 1) return false;
        StatusInfo status = selected.get(0);
        if (status == null || status.getX() == 'U') return false;
        return status.getY() == 'M' || status.getY() == 'D';
    }

    static boolean canDiffCachedSelectedStatus(boolean statusTabActive, List<StatusInfo> selected, String diffTool) {
        if (diffTool == null || diffTool.isBlank()) return false;
        if (!statusTabActive || selected == null || selected.size() != 1) return false;
        StatusInfo status = selected.get(0);
        return status != null && (status.getX() == 'M' || status.getX() == 'A');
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

    @FXML
    private void diffSelectedStatus() {
        runSelectedStatusDiff(false);
    }

    @FXML
    private void diffCachedSelectedStatus() {
        runSelectedStatusDiff(true);
    }

    private void runSelectedStatusDiff(boolean cached) {
        List<StatusInfo> selected = List.copyOf(statusTable.getSelectionModel().getSelectedItems());
        String diffTool = appConfig.getPreferences().diffTool();
        boolean statusTabActive = detailsTabPane.getSelectionModel().getSelectedItem() == StatusPane;
        boolean eligible = cached
                ? canDiffCachedSelectedStatus(statusTabActive, selected, diffTool)
                : canDiffSelectedStatus(statusTabActive, selected, diffTool);
        if (!eligible) return;

        StatusInfo status = selected.get(0);
        String repositoryName = status.getRepository();
        Path directory = selectedDirectory.resolve(repositoryName).normalize();
        ArrayList<String> command = new ArrayList<>();
        String gitExecutable = appConfig.getProgramPath("git");
        if (gitExecutable.isBlank()) {
            showMessage("Git is not configured", "Set a Git executable path in Preferences.");
            return;
        }
        command.add(gitExecutable);
        Map<String, String> environment = Map.of();
        String configuredToolPath = appConfig.getProgramPath(AppConfig.programPathKeyForDiffTool(diffTool));
        if (configuredToolPath.isBlank()) {
            showMessage("DiffTool is not configured", "Set a program path for " + diffTool + " in Preferences.");
            return;
        }
        if ("winmerge".equals(diffTool)) {
            if (!isWindows()) {
                showMessage("WinMergeU is unavailable", "WinMergeU is supported only on Windows.");
                return;
            }
            String winMergeCommand = "\"$WINMERGEU\" -e -ub -dl \"Base - $LOCAL\" "
                    + "-dr \"Mine - $REMOTE\" \"$LOCAL\" \"$REMOTE\"";
            command.add("-c");
            command.add("difftool.winmerge.path=" + configuredToolPath);
            command.add("-c");
            command.add("difftool.winmerge.cmd=" + winMergeCommand);
            environment = Map.of("WINMERGEU", configuredToolPath);
            command.addAll(List.of("difftool", "-y"));
            if (cached) command.add("--cached");
            command.addAll(List.of("--tool=winmerge", "--", status.getFile()));
        } else if ("meld".equals(diffTool) || "p4merge".equals(diffTool)) {
            command.add("-c");
            command.add("difftool." + diffTool + ".path=" + configuredToolPath);
            command.addAll(List.of("difftool", "-y"));
            if (cached) command.add("--cached");
            command.addAll(List.of("--tool=" + diffTool, "--", status.getFile()));
        } else {
            showMessage("Unsupported DiffTool", diffTool);
            return;
        }

        Map<String, String> processEnvironment = environment;
        Thread diffThread = new Thread(() -> {
            try {
                ProcessBuilder processBuilder = new ProcessBuilder(command)
                        .directory(directory.toFile())
                        .redirectErrorStream(true);
                processBuilder.environment().putAll(processEnvironment);
                Process process = processBuilder.start();
                String output = new String(process.getInputStream().readAllBytes(), StandardCharsets.UTF_8);
                int exitCode = process.waitFor();
                if (exitCode != 0) {
                    Platform.runLater(() -> showMessage("Git difftool failed", repositoryName + ":\n" + output));
                }
            } catch (IOException exception) {
                Platform.runLater(() -> showMessage("Git difftool failed",
                        repositoryName + ":\n" + exception.getMessage()));
            } catch (InterruptedException exception) {
                Thread.currentThread().interrupt();
                Platform.runLater(() -> showMessage("Git difftool interrupted", repositoryName));
            }
        }, "git-difftool-" + repositoryName);
        diffThread.setDaemon(true);
        diffThread.start();
    }

    private static boolean isWindows() {
        return System.getProperty("os.name", "").toLowerCase(java.util.Locale.ROOT).contains("win");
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
        List<RepositoryInfo> selectedRepositories = repositoriesList.stream()
                .filter(repository -> repository.isChecked("Status"))
                .toList();
        if (selectedRepositories.isEmpty()) {
            showMessage("Commit", "Select one or more repositories first.");
            return;
        }

        Window owner = RepositoriesListTable.getScene() == null
                ? null : RepositoriesListTable.getScene().getWindow();
        Optional<CommitDialog.CommitRequest> commitRequest =
                new CommitDialog(appConfig, owner, selectedRepositories).showAndWait();
        if (commitRequest.isEmpty()) return;

        CommitDialog.CommitRequest request = commitRequest.get();
        List<CompletableFuture<CommitOutcome>> commands = new ArrayList<>();
        for (RepositoryInfo repository : selectedRepositories) {
            ArrayList<String> command = new ArrayList<>(List.of("git", "commit"));
            if (request.amend()) {
                command.add("--amend");
                if (!request.editMessage()) {
                    command.add("--no-edit");
                } else {
                    command.add("-m");
                    command.add(request.message());
                }
            } else {
                command.add("-m");
                command.add(request.message());
            }
            commands.add(gitThread.execute(repository.getFullPath(), command)
                    .handle((result, error) -> new CommitOutcome(repository.getDirectory(), result, error)));
        }

        CompletableFuture.allOf(commands.toArray(CompletableFuture[]::new))
                .whenComplete((ignored, error) -> Platform.runLater(() -> {
                    List<String> failures = commands.stream()
                            .map(CompletableFuture::join)
                            .filter(outcome -> outcome.error() != null || outcome.result().exitCode() != 0)
                            .map(outcome -> outcome.repository() + ":\n" +
                                    (outcome.error() == null ? outcome.result().output() : outcome.error().getMessage()))
                            .toList();
                    if (!failures.isEmpty()) showMessage("Git commit failed", String.join("\n\n", failures));
                    refreshStatuses();
                }));
    }

    void showMessage(String title, String message) {
        Alert alert = new Alert(Alert.AlertType.INFORMATION);
        alert.setTitle(title);
        alert.setHeaderText(null);
        alert.setContentText(message == null ? "An unexpected error occurred." : message);
        UiFontSize.apply(alert.getDialogPane(), appConfig);
        alert.showAndWait();
    }
}
