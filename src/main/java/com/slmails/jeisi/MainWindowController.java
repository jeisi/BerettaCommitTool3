package com.slmails.jeisi;

import javafx.collections.FXCollections;
import javafx.fxml.FXML;
import javafx.scene.control.Alert;
import javafx.scene.control.Button;
import javafx.scene.control.CheckBox;
import javafx.scene.control.Label;
import javafx.scene.control.TableCell;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.beans.property.ReadOnlyObjectWrapper;
import javafx.beans.property.ReadOnlyStringWrapper;
import javafx.stage.DirectoryChooser;
import javafx.stage.Stage;
import javafx.stage.Window;

import java.io.File;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

public class MainWindowController {
    @FXML private TableView<RepositoryInfo> RepositoriesListTable;
    @FXML private TableColumn<RepositoryInfo, Boolean> checkColumn;
    @FXML private TableColumn<RepositoryInfo, String> repositoryColumn;
    @FXML private Button commitButton;

    private Path selectedDirectory;
    private AppConfig.Settings settings;
    private final ArrayList<RepositoryInfo> RepositoriesList = new ArrayList<>();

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
                setGraphic(checkBox);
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
        repositoryColumn.setCellValueFactory(cell -> new ReadOnlyStringWrapper(cell.getValue().getDirectory().toString()));
        RepositoriesListTable.setPlaceholder(new Label("No repositories found"));
        refreshRepositories();
    }

    Path getSelectedDirectory() {
        return selectedDirectory;
    }

    AppConfig.Settings getSettings() {
        return settings;
    }

    @FXML
    private void chooseDirectory() {
        DirectoryChooser chooser = new DirectoryChooser();
        chooser.setTitle("Choose a directory");
        chooser.setInitialDirectory(selectedDirectory.toFile().isDirectory() ? selectedDirectory.toFile() : new File(System.getProperty("user.home")));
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
        Path repositoryListFile = selectedDirectory.resolve(".git_repositories.lst");
        try {
            if (Files.exists(repositoryListFile)) {
                for (String directoryName : Files.readAllLines(repositoryListFile)) {
                    if (!directoryName.isBlank()) {
                        RepositoriesList.add(new RepositoryInfo(true, Path.of(directoryName.trim())));
                    }
                }
            } else {
                RepositoriesList.add(new RepositoryInfo(true, Path.of(".")));
            }
            RepositoriesListTable.setItems(FXCollections.observableArrayList(RepositoriesList));
        } catch (Exception exception) {
            showMessage("Unable to read directory", exception.getMessage());
        }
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
