package com.slmails.jeisi;

import javafx.collections.FXCollections;
import javafx.scene.control.Button;
import javafx.scene.control.ButtonBar;
import javafx.scene.control.ButtonType;
import javafx.scene.control.Dialog;
import javafx.scene.control.ListCell;
import javafx.scene.control.ListView;
import javafx.scene.control.RadioButton;
import javafx.scene.control.SelectionMode;
import javafx.scene.control.ToggleGroup;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;
import javafx.stage.DirectoryChooser;
import javafx.stage.Window;

import java.io.File;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.function.BiFunction;

public final class DirectorySelectionDialog {
    static final String WINDOW_NAME = "DirectorySelectionDialog";

    private final AppConfig appConfig;
    private final Window owner;
    private final BiFunction<Window, Path, File> directoryChooser;
    private final List<Path> directories;

    public DirectorySelectionDialog(AppConfig appConfig, Window owner) {
        this(appConfig, owner, (dialogOwner, initial) -> {
            DirectoryChooser chooser = new DirectoryChooser();
            chooser.setTitle("Choose a directory");
            if (initial != null && initial.toFile().isDirectory()) chooser.setInitialDirectory(initial.toFile());
            return chooser.showDialog(dialogOwner);
        });
    }

    DirectorySelectionDialog(AppConfig appConfig, Window owner, BiFunction<Window, Path, File> directoryChooser) {
        if (appConfig == null) throw new IllegalArgumentException("appConfig must not be null");
        if (owner == null) throw new IllegalArgumentException("owner must not be null");
        if (directoryChooser == null) throw new IllegalArgumentException("directoryChooser must not be null");
        this.appConfig = appConfig;
        this.owner = owner;
        this.directoryChooser = directoryChooser;
        this.directories = new ArrayList<>(appConfig.getRegisteredDirectories());
    }

    public Optional<Path> showAndWait() {
        Dialog<Path> dialog = new Dialog<>();
        dialog.initOwner(owner);
        dialog.setTitle("Select directory");
        dialog.setResizable(true);
        ButtonType okType = new ButtonType("OK", ButtonBar.ButtonData.OK_DONE);
        ButtonType cancelType = new ButtonType("Cancel", ButtonBar.ButtonData.CANCEL_CLOSE);
        dialog.getDialogPane().getButtonTypes().addAll(okType, cancelType);

        ListView<Path> directoryList = new ListView<>();
        directoryList.setId("directory-list");
        directoryList.getSelectionModel().setSelectionMode(SelectionMode.SINGLE);
        directoryList.setCellFactory(list -> new ListCell<>() {
            @Override protected void updateItem(Path item, boolean empty) {
                super.updateItem(item, empty);
                setText(empty || item == null ? null : item.toString());
            }
        });
        directoryList.setItems(FXCollections.observableArrayList());

        RadioButton alphabeticalOrder = new RadioButton("alphabetical order");
        alphabeticalOrder.setId("alphabetical-order");
        RadioButton sortByNewest = new RadioButton("sort by newest");
        sortByNewest.setId("sort-by-newest");
        ToggleGroup sortGroup = new ToggleGroup();
        alphabeticalOrder.setToggleGroup(sortGroup);
        sortByNewest.setToggleGroup(sortGroup);
        sortByNewest.setSelected(true);

        Button newButton = new Button("新規");
        Button deleteButton = new Button("削除");
        Region spacer = new Region();
        HBox.setHgrow(spacer, Priority.ALWAYS);
        HBox sorting = new HBox(12, alphabeticalOrder, sortByNewest, spacer, newButton, deleteButton);
        sorting.setAlignment(javafx.geometry.Pos.CENTER_LEFT);
        VBox content = new VBox(10, sorting, directoryList);
        VBox.setVgrow(directoryList, Priority.ALWAYS);
        dialog.getDialogPane().setContent(content);
        UiFontSize.apply(dialog.getDialogPane(), appConfig);

        Button okButton = (Button) dialog.getDialogPane().lookupButton(okType);
        okButton.setDisable(true);
        deleteButton.setDisable(true);
        directoryList.getSelectionModel().selectedItemProperty().addListener((observable, oldValue, newValue) -> {
            okButton.setDisable(newValue == null);
            deleteButton.setDisable(newValue == null);
        });
        Runnable updateList = () -> {
            Path selected = directoryList.getSelectionModel().getSelectedItem();
            List<Path> ordered = new ArrayList<>(directories);
            if (alphabeticalOrder.isSelected()) {
                ordered.sort(Comparator.comparing(Path::toString));
            }
            directoryList.setItems(FXCollections.observableArrayList(ordered));
            if (selected != null && ordered.contains(selected)) directoryList.getSelectionModel().select(selected);
        };
        alphabeticalOrder.selectedProperty().addListener((observable, oldValue, newValue) -> updateList.run());
        sortByNewest.selectedProperty().addListener((observable, oldValue, newValue) -> updateList.run());
        updateList.run();

        deleteButton.setOnAction(event -> {
            Path selected = directoryList.getSelectionModel().getSelectedItem();
            if (selected != null) {
                directories.remove(selected);
                updateList.run();
            }
        });
        newButton.setOnAction(event -> {
            Path selected = directoryList.getSelectionModel().getSelectedItem();
            Path initial = selected != null ? selected : directories.isEmpty() ? null : directories.get(0);
            File chosen = directoryChooser.apply(owner, initial);
            if (chosen != null) {
                Path path = chosen.toPath().toAbsolutePath().normalize();
                directories.remove(path);
                directories.add(0, path);
                updateList.run();
                directoryList.getSelectionModel().select(path);
                accept(dialog, directoryList, path);
            }
        });
        directoryList.setOnMouseClicked(event -> {
            if (event.getClickCount() == 2 && directoryList.getSelectionModel().getSelectedItem() != null) {
                okButton.fire();
            }
        });
        okButton.setOnAction(event -> {
            Path selected = directoryList.getSelectionModel().getSelectedItem();
            if (selected != null) accept(dialog, directoryList, selected);
        });
        dialog.setResultConverter(button -> button == okType
                ? directoryList.getSelectionModel().getSelectedItem() : null);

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
            appConfig.setWindowRectangle(WINDOW_NAME,
                    dialog.getX(), dialog.getY(), dialog.getWidth(), dialog.getHeight());
            appConfig.setRegisteredDirectories(directories);
        });
        return dialog.showAndWait();
    }

    private void accept(Dialog<Path> dialog, ListView<Path> directoryList, Path selected) {
        directories.remove(selected);
        directories.add(0, selected);
        directoryList.getSelectionModel().select(selected);
        dialog.setResult(selected);
        dialog.close();
    }
}
