package com.slmails.jeisi;

import javafx.application.Platform;
import javafx.beans.property.ReadOnlyObjectWrapper;
import javafx.beans.property.ReadOnlyStringWrapper;
import javafx.collections.FXCollections;
import javafx.fxml.FXML;
import javafx.scene.control.Alert;
import javafx.scene.control.CheckBox;
import javafx.scene.control.Label;
import javafx.scene.control.SelectionMode;
import javafx.scene.control.TableCell;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.scene.control.Tab;
import javafx.scene.control.TabPane;
import javafx.scene.text.Font;
import javafx.scene.text.FontWeight;
import javafx.stage.DirectoryChooser;
import javafx.stage.Stage;
import javafx.stage.Window;

import java.io.File;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

public class MainWindowController {
    @FXML private TableView<RepositoryInfo> RepositoriesListTable;
    @FXML private TableColumn<RepositoryInfo, Boolean> checkColumn;
    @FXML private TableColumn<RepositoryInfo, String> repositoryColumn;
    @FXML private TabPane detailsTabPane;
    @FXML private Tab StatusPane;
    @FXML private TableView<StatusInfo> StatusTable;
    @FXML private TableColumn<StatusInfo, String> statusXColumn;
    @FXML private TableColumn<StatusInfo, String> statusYColumn;
    @FXML private TableColumn<StatusInfo, String> statusFileColumn;
    @FXML private TableColumn<StatusInfo, String> statusRepositoryColumn;

    private Path selectedDirectory;
    private AppConfig.Settings settings;
    private final ArrayList<RepositoryInfo> RepositoriesList = new ArrayList<>();
    private final HashMap<String, ArrayList<StatusInfo>> statusInfoMap = new HashMap<>();
    private final Set<String> runningRepositories = new HashSet<>();
    private final GitThread gitThread = new GitThread();
    private boolean statusInfoLoaded;
    private long statusGeneration;

    @FXML
    private void initialize() {
        settings = AppConfig.loadSettings();
        selectedDirectory = settings.currentDirectory();

        checkColumn.setCellValueFactory(cell -> new ReadOnlyObjectWrapper<>(cell.getValue().isChecked()));
        checkColumn.setCellFactory(column -> new TableCell<>() {
            private final CheckBox checkBox = new CheckBox();
            {
                checkBox.setOnAction(event -> {
                    RepositoryInfo item = getTableRow() == null ? null : getTableRow().getItem();
                    if (item != null) item.setChecked(checkBox.isSelected());
                });
                setStyle("-fx-alignment: CENTER;");
            }
            @Override protected void updateItem(Boolean value, boolean empty) {
                super.updateItem(value, empty);
                RepositoryInfo item = empty || getTableRow() == null ? null : getTableRow().getItem();
                checkBox.setDisable(item == null);
                checkBox.setSelected(item != null && item.isChecked());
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
        RepositoriesListTable.getSelectionModel().getSelectedItems().addListener(
                (javafx.collections.ListChangeListener<RepositoryInfo>) change -> showSelectedStatuses());

        statusXColumn.setCellValueFactory(cell -> new ReadOnlyStringWrapper(String.valueOf(cell.getValue().getX())));
        statusYColumn.setCellValueFactory(cell -> new ReadOnlyStringWrapper(String.valueOf(cell.getValue().getY())));
        statusFileColumn.setCellValueFactory(cell -> new ReadOnlyStringWrapper(cell.getValue().getFile()));
        statusRepositoryColumn.setCellValueFactory(cell -> new ReadOnlyStringWrapper(cell.getValue().getRepository()));
        StatusTable.setPlaceholder(new Label("Select a repository to view its status"));

        detailsTabPane.getSelectionModel().selectedItemProperty().addListener((observable, oldTab, newTab) -> {
            if (newTab == StatusPane) {
                loadStatusesIfNeeded();
            }
        });
        refreshRepositories();
        if (detailsTabPane.getSelectionModel().getSelectedItem() == StatusPane) {
            loadStatusesIfNeeded();
        }
    }

    Path getSelectedDirectory() {
        return selectedDirectory;
    }

    AppConfig.Settings getSettings() {
        return settings;
    }

    List<Double> getStatusColumnWidths() {
        return StatusTable.getColumns().stream().map(TableColumn::getWidth).toList();
    }

    void applyStatusColumnWidths(List<Double> widths) {
        int count = Math.min(widths.size(), StatusTable.getColumns().size());
        for (int index = 0; index < count; index++) {
            double width = widths.get(index);
            if (Double.isFinite(width) && width > 0) {
                StatusTable.getColumns().get(index).setPrefWidth(width);
            }
        }
    }

    @FXML
    private void chooseDirectory() {
        DirectoryChooser chooser = new DirectoryChooser();
        chooser.setTitle("Choose a directory");
        chooser.setInitialDirectory(selectedDirectory.toFile().isDirectory()
                ? selectedDirectory.toFile() : new File(System.getProperty("user.home")));
        Window window = RepositoriesListTable.getScene().getWindow();
        File directory = chooser.showDialog(window);
        if (directory != null) {
            selectedDirectory = directory.toPath();
            updateWindowTitle();
            refreshRepositories();
        }
    }

    private void updateWindowTitle() {
        if (RepositoriesListTable.getScene() != null
                && RepositoriesListTable.getScene().getWindow() instanceof Stage stage) {
            stage.setTitle("BerettaCommitTool: " + selectedDirectory);
        }
    }

    @FXML
    private void refreshRepositories() {
        RepositoriesList.clear();
        statusInfoMap.clear();
        runningRepositories.clear();
        statusInfoLoaded = false;
        statusGeneration++;
        Path repositoryListFile = selectedDirectory.resolve(".git_repositories.lst");
        try {
            if (Files.exists(repositoryListFile)) {
                for (String directoryName : Files.readAllLines(repositoryListFile)) {
                    if (!directoryName.isBlank()) {
                        RepositoriesList.add(new RepositoryInfo(true, directoryName.trim()));
                    }
                }
            } else {
                RepositoriesList.add(new RepositoryInfo(true, "."));
            }
            RepositoriesListTable.setItems(FXCollections.observableArrayList(RepositoriesList));
            if (detailsTabPane.getSelectionModel().getSelectedItem() == StatusPane) {
                loadStatusesIfNeeded();
            }
        } catch (Exception exception) {
            RepositoriesListTable.setItems(FXCollections.observableArrayList());
            showMessage("Unable to read repositories", exception.getMessage());
        }
    }

    private void loadStatusesIfNeeded() {
        if (statusInfoLoaded) return;
        statusInfoLoaded = true;
        long generation = statusGeneration;
        statusInfoMap.clear();
        runningRepositories.clear();

        for (RepositoryInfo repository : RepositoriesList) {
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
                        showSelectedStatuses();
                    }));
        }
        showSelectedStatuses();
    }

    private void showSelectedStatuses() {
        ArrayList<StatusInfo> selectedStatuses = new ArrayList<>();
        for (RepositoryInfo repository : RepositoriesListTable.getSelectionModel().getSelectedItems()) {
            ArrayList<StatusInfo> infos = statusInfoMap.get(repository.getDirectory());
            if (infos != null) selectedStatuses.addAll(infos);
        }
        StatusTable.setItems(FXCollections.observableArrayList(selectedStatuses));
    }

    @FXML
    private void commit() {
        long selected = RepositoriesList.stream().filter(RepositoryInfo::isChecked).count();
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
