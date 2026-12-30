package com.slmails.jeisi;

import javafx.collections.FXCollections;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.control.Button;
import javafx.scene.control.ButtonBar;
import javafx.scene.control.ButtonType;
import javafx.scene.control.CheckBox;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Dialog;
import javafx.scene.control.Label;
import javafx.scene.control.RadioButton;
import javafx.scene.control.TextField;
import javafx.scene.control.Tab;
import javafx.scene.control.TabPane;
import javafx.scene.control.ToggleGroup;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.HBox;
import javafx.stage.FileChooser;
import javafx.stage.Window;

import java.io.File;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

public final class PreferenceDialog {
    private final AppConfig.Preferences current;
    private final AppConfig appConfig;
    private final Window owner;

    public PreferenceDialog(AppConfig appConfig, Window owner) {
        if (appConfig == null) throw new IllegalArgumentException("appConfig must not be null");
        if (owner == null) throw new IllegalArgumentException("owner must not be null");
        this.appConfig = appConfig;
        this.current = appConfig.getPreferences();
        this.owner = owner;
    }

    public Optional<AppConfig.Preferences> showAndWait() {
        return createDialog().showAndWait();
    }

    Dialog<AppConfig.Preferences> createDialog() {
        Dialog<AppConfig.Preferences> dialog = new Dialog<>();
        dialog.initOwner(owner);
        dialog.setTitle("Preferences");
        dialog.setResizable(true);
        ButtonType okType = new ButtonType("OK", ButtonBar.ButtonData.OK_DONE);
        ButtonType cancelType = new ButtonType("Cancel", ButtonBar.ButtonData.CANCEL_CLOSE);
        dialog.getDialogPane().getButtonTypes().addAll(okType, cancelType);

        ComboBox<String> fontSize = new ComboBox<>();
        fontSize.setId("preference-font-size");
        var sizes = FXCollections.observableArrayList("System default");
        for (int size = 8; size <= 32; size++) {
            sizes.add(size + " pt");
            if (size == 10) sizes.add("10.5 pt");
        }
        fontSize.setItems(sizes);
        fontSize.setValue(current.fontSize() == null ? "System default" : formatFontSize(current.fontSize()));

        Map<String, TextField> pathFields = new LinkedHashMap<>();
        GridPane pathGrid = new GridPane();
        pathGrid.setHgap(8);
        pathGrid.setVgap(6);
        for (int index = 0; index < AppConfig.PROGRAM_NAMES.size(); index++) {
            String tool = AppConfig.PROGRAM_NAMES.get(index);
            Label label = new Label(tool);
            TextField pathField = new TextField(current.toolPaths().getOrDefault(tool, ""));
            pathField.setId("preference-path-" + tool);
            Button browse = new Button("Browse...");
            browse.setOnAction(event -> chooseFile(pathField));
            pathGrid.add(label, 0, index);
            pathGrid.add(pathField, 1, index);
            pathGrid.add(browse, 2, index);
            GridPane.setHgrow(pathField, javafx.scene.layout.Priority.ALWAYS);
            pathFields.put(tool, pathField);
        }

        ToggleGroup diffGroup = new ToggleGroup();
        ToggleGroup mergeGroup = new ToggleGroup();
        Map<String, RadioButton> diffButtons = createToolButtons(diffGroup, "diff", pathFields);
        Map<String, RadioButton> mergeButtons = createToolButtons(mergeGroup, "merge", pathFields);
        selectConfiguredTool(diffButtons, current.diffTool(), current.toolPaths());
        selectConfiguredTool(mergeButtons, current.mergeTool(), current.toolPaths());

        CheckBox removeComments = new CheckBox("マージ時のデフォルトコミットメッセージのコメントを外す");
        removeComments.setId("preference-remove-merge-message-comments");
        removeComments.setSelected(current.removeMergeMessageComments());

        GridPane propertyGrid = new GridPane();
        propertyGrid.setPadding(new Insets(12));
        propertyGrid.setHgap(12);
        propertyGrid.setVgap(12);
        propertyGrid.add(new Label("Font size"), 0, 0);
        propertyGrid.add(fontSize, 1, 0);
        propertyGrid.add(new Label("DiffTool"), 0, 1);
        propertyGrid.add(toolButtonRow(diffButtons), 1, 1);
        propertyGrid.add(new Label("MergeTool"), 0, 2);
        propertyGrid.add(toolButtonRow(mergeButtons), 1, 2);
        propertyGrid.add(new Label("Commit"), 0, 3);
        propertyGrid.add(removeComments, 1, 3);

        GridPane programsGrid = new GridPane();
        programsGrid.setPadding(new Insets(12));
        programsGrid.setHgap(12);
        programsGrid.setVgap(12);
        programsGrid.add(pathGrid, 0, 0);
        GridPane.setHgrow(pathGrid, javafx.scene.layout.Priority.ALWAYS);

        Tab propertyTab = new Tab("Property", propertyGrid);
        propertyTab.setClosable(false);
        Tab programsTab = new Tab("Programs", programsGrid);
        programsTab.setClosable(false);
        TabPane tabs = new TabPane(propertyTab, programsTab);
        tabs.setId("preference-tabs");
        dialog.getDialogPane().setContent(tabs);
        UiFontSize.apply(dialog.getDialogPane(), appConfig);
        dialog.getDialogPane().setPrefWidth(720);

        dialog.setResultConverter(button -> {
            if (button != okType) return null;
            Map<String, String> paths = new LinkedHashMap<>();
            pathFields.forEach((tool, field) -> paths.put(tool, field.getText().trim()));
            return new AppConfig.Preferences(parseFontSize(fontSize.getValue()), paths,
                    selectedTool(diffGroup, paths), selectedTool(mergeGroup, paths), removeComments.isSelected());
        });
        return dialog;
    }

    private Map<String, RadioButton> createToolButtons(ToggleGroup group, String prefix,
                                                        Map<String, TextField> pathFields) {
        Map<String, RadioButton> buttons = new LinkedHashMap<>();
        for (String tool : AppConfig.DIFF_MERGE_PROGRAM_NAMES) {
            RadioButton button = new RadioButton(tool);
            button.setId("preference-" + prefix + "-" + tool);
            button.setToggleGroup(group);
            TextField pathField = pathFields.get(AppConfig.programPathKeyForDiffTool(tool));
            Runnable updateDisable = () -> button.setDisable(pathField.getText().isBlank());
            pathField.textProperty().addListener((observable, oldValue, newValue) -> updateDisable.run());
            updateDisable.run();
            buttons.put(tool, button);
        }
        return buttons;
    }

    private static void selectConfiguredTool(Map<String, RadioButton> buttons, String tool,
                                             Map<String, String> programPaths) {
        String initialTool = initialToolSelection(tool, programPaths);
        RadioButton button = buttons.get(initialTool);
        if (button != null && !button.isDisabled()) button.setSelected(true);
    }

    static String initialToolSelection(String configuredTool, Map<String, String> programPaths) {
        if (AppConfig.DIFF_MERGE_PROGRAM_NAMES.contains(configuredTool)
                && !programPaths.getOrDefault(AppConfig.programPathKeyForDiffTool(configuredTool), "").isBlank()) {
            return configuredTool;
        }
        for (String candidate : AppConfig.DIFF_MERGE_PROGRAM_NAMES) {
            if (!programPaths.getOrDefault(AppConfig.programPathKeyForDiffTool(candidate), "").isBlank()) {
                return candidate;
            }
        }
        return "";
    }

    private static String selectedTool(ToggleGroup group, Map<String, String> paths) {
        if (group.getSelectedToggle() instanceof RadioButton selected) {
            for (String tool : AppConfig.DIFF_MERGE_PROGRAM_NAMES) {
                if (selected.getId().endsWith("-" + tool)
                        && !paths.getOrDefault(AppConfig.programPathKeyForDiffTool(tool), "").isBlank()) return tool;
            }
        }
        return "";
    }

    private static HBox toolButtonRow(Map<String, RadioButton> buttons) {
        HBox row = new HBox(12);
        for (String tool : AppConfig.DIFF_MERGE_PROGRAM_NAMES) row.getChildren().add(buttons.get(tool));
        return row;
    }

    private void chooseFile(TextField pathField) {
        FileChooser chooser = new FileChooser();
        chooser.setTitle("Choose program");
        String currentPath = pathField.getText().trim();
        if (!currentPath.isEmpty()) {
            try {
                Path parent = Path.of(currentPath).toAbsolutePath().getParent();
                if (parent != null && Files.isDirectory(parent)) chooser.setInitialDirectory(parent.toFile());
            } catch (RuntimeException ignored) {
                // The text field remains the source of truth when it is not a valid path.
            }
        }
        File selected = chooser.showOpenDialog(owner);
        if (selected != null) pathField.setText(selected.getAbsolutePath());
    }

    private static String formatFontSize(double size) {
        return size == Math.rint(size) ? (int) size + " pt" : size + " pt";
    }

    private static Double parseFontSize(String value) {
        if (value == null || value.equals("System default")) return null;
        return Double.parseDouble(value.replace(" pt", ""));
    }
}
