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
import javafx.scene.control.cell.PropertyValueFactory;
import javafx.stage.DirectoryChooser;
import javafx.stage.Stage;
import javafx.stage.Window;

import java.io.File;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Comparator;

public class MainWindowController {
    @FXML private TableView<RepositoryItem> repositoryTable;
    @FXML private TableColumn<RepositoryItem, Boolean> checkColumn;
    @FXML private TableColumn<RepositoryItem, String> repositoryColumn;
    @FXML private Button commitButton;

    private Path selectedDirectory = Path.of(System.getProperty("user.home"));

    @FXML
    private void initialize() {
        checkColumn.setCellValueFactory(new PropertyValueFactory<>("checked"));
        checkColumn.setCellFactory(column -> new TableCell<>() {
            private final CheckBox checkBox = new CheckBox();
            {
                checkBox.setOnAction(event -> {
                    RepositoryItem item = getTableRow() == null ? null : getTableRow().getItem();
                    if (item != null) item.setChecked(checkBox.isSelected());
                });
                setGraphic(checkBox);
                setStyle("-fx-alignment: CENTER;");
            }
            @Override protected void updateItem(Boolean value, boolean empty) {
                super.updateItem(value, empty);
                RepositoryItem item = empty || getTableRow() == null ? null : getTableRow().getItem();
                checkBox.setDisable(item == null);
                checkBox.setSelected(item != null && item.isChecked());
                setGraphic(empty ? null : checkBox);
            }
        });
        repositoryColumn.setCellValueFactory(new PropertyValueFactory<>("name"));
        repositoryTable.setPlaceholder(new Label("No repositories found"));
        refreshRepositories();
    }

    @FXML
    private void chooseDirectory() {
        DirectoryChooser chooser = new DirectoryChooser();
        chooser.setTitle("Choose a directory");
        chooser.setInitialDirectory(selectedDirectory.toFile().isDirectory() ? selectedDirectory.toFile() : new File(System.getProperty("user.home")));
        Window window = repositoryTable.getScene().getWindow();
        File directory = chooser.showDialog(window);
        if (directory != null) {
            selectedDirectory = directory.toPath();
            updateWindowTitle();
            refreshRepositories();
        }
    }

    private void updateWindowTitle() {
        if (repositoryTable.getScene() != null
                && repositoryTable.getScene().getWindow() instanceof Stage stage) {
            stage.setTitle("BerettaCommitTool: " + selectedDirectory);
        }
    }

    @FXML
    private void refreshRepositories() {
        try (var paths = Files.list(selectedDirectory)) {
            var repositories = paths
                    .filter(Files::isDirectory)
                    .filter(path -> Files.isDirectory(path.resolve(".git")) || Files.isRegularFile(path.resolve(".git")))
                    .sorted(Comparator.comparing(path -> path.getFileName().toString(), String.CASE_INSENSITIVE_ORDER))
                    .map(path -> new RepositoryItem(path.getFileName().toString()))
                    .toList();
            repositoryTable.setItems(FXCollections.observableArrayList(repositories));
        } catch (Exception exception) {
            showMessage("Unable to read directory", exception.getMessage());
        }
    }

    @FXML
    private void commit() {
        long selected = repositoryTable.getItems().stream().filter(RepositoryItem::isChecked).count();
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
