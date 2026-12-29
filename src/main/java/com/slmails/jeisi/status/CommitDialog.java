package com.slmails.jeisi.status;

import com.slmails.jeisi.AppConfig;
import com.slmails.jeisi.RepositoryInfo;
import com.slmails.jeisi.WindowRectangle;
import com.slmails.jeisi.UiFontSize;
import javafx.application.Platform;
import javafx.event.ActionEvent;
import javafx.geometry.Pos;
import javafx.scene.control.Alert;
import javafx.scene.control.Button;
import javafx.scene.control.ButtonBar;
import javafx.scene.control.ButtonType;
import javafx.scene.control.CheckBox;
import javafx.scene.control.CustomMenuItem;
import javafx.scene.control.Dialog;
import javafx.scene.control.Label;
import javafx.scene.control.MenuButton;
import javafx.scene.control.TextArea;
import javafx.scene.control.Tooltip;
import javafx.scene.input.KeyCode;
import javafx.scene.input.KeyCodeCombination;
import javafx.scene.input.KeyCombination;
import javafx.scene.input.KeyEvent;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;
import javafx.stage.Window;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

public final class CommitDialog {
    public static final String WINDOW_NAME = "CommitDialog";
    private static final int HISTORY_DISPLAY_LENGTH = 30;

    private final AppConfig appConfig;
    private final Window owner;
    private final List<RepositoryInfo> repositories;

    public CommitDialog(AppConfig appConfig, Window owner, List<RepositoryInfo> repositories) {
        this.appConfig = Objects.requireNonNull(appConfig, "appConfig");
        this.owner = Objects.requireNonNull(owner, "owner");
        this.repositories = List.copyOf(Objects.requireNonNull(repositories, "repositories"));
    }

    public Optional<CommitRequest> showAndWait() {
        Dialog<CommitRequest> dialog = new Dialog<>();
        dialog.initOwner(owner);
        dialog.setTitle("Commit");
        //dialog.setHeaderText("Commit message");
        dialog.setResizable(true);

        ButtonType okType = new ButtonType("OK", ButtonBar.ButtonData.OK_DONE);
        ButtonType cancelType = new ButtonType("Cancel", ButtonBar.ButtonData.CANCEL_CLOSE);
        dialog.getDialogPane().getButtonTypes().addAll(okType, cancelType);

        TextArea messageInput = new TextArea();
        messageInput.setId("commit-message-input");
        messageInput.setPromptText("Enter a commit message");
        messageInput.setWrapText(true);
        messageInput.setPrefRowCount(14);

        MenuButton historyButton = new MenuButton("最近のコミットメッセージ");
        historyButton.setId("commit-message-history");
        List<String> messageHistory = appConfig.getCommitMessageHistory();
        for (String message : messageHistory) {
            Label messageLabel = new Label(summarizeMessage(message));
            messageLabel.setTooltip(new Tooltip(message));
            CustomMenuItem historyItem = new CustomMenuItem(messageLabel, true);
            historyItem.setOnAction(event -> messageInput.setText(message));
            historyButton.getItems().add(historyItem);
        }

        CheckBox amend = new CheckBox("amend");
        amend.setId("commit-amend-checkbox");
        CheckBox editMessage = new CheckBox("edit msg");
        editMessage.setId("commit-edit-message-checkbox");
        editMessage.setVisible(false);
        editMessage.setManaged(false);
        editMessage.visibleProperty().bind(amend.selectedProperty());
        editMessage.managedProperty().bind(amend.selectedProperty());
        messageInput.disableProperty().bind(amend.selectedProperty().and(editMessage.selectedProperty().not()));
        historyButton.disableProperty().bind(amend.selectedProperty().and(editMessage.selectedProperty().not()));
        amend.selectedProperty().addListener((observable, wasSelected, isSelected) -> {
            if (isSelected) {
                editMessage.setSelected(false);
                messageInput.setText(loadAmendMessage());
            }
        });

        HBox controls = new HBox(8, historyButton, amend, editMessage);
        controls.setAlignment(Pos.CENTER_LEFT);
        VBox content = new VBox(8, controls, messageInput);
        VBox.setVgrow(messageInput, Priority.ALWAYS);
        dialog.getDialogPane().setContent(content);
        UiFontSize.apply(dialog.getDialogPane(), appConfig);
        dialog.getDialogPane().setPrefSize(760, 520);

        Button okButton = (Button) dialog.getDialogPane().lookupButton(okType);
        Button cancelButton = (Button) dialog.getDialogPane().lookupButton(cancelType);
        KeyCodeCombination commitShortcut = new KeyCodeCombination(KeyCode.ENTER, KeyCombination.SHORTCUT_DOWN);
        messageInput.addEventFilter(KeyEvent.KEY_PRESSED, event -> {
            if (commitShortcut.match(event)) {
                event.consume();
                if (!okButton.isDisabled()) okButton.fire();
            }
        });
        okButton.addEventFilter(ActionEvent.ACTION, event -> {
            event.consume();
            CommitRequest request = new CommitRequest(messageInput.getText(), amend.isSelected(), editMessage.isSelected());
            okButton.setDisable(true);
            cancelButton.setDisable(true);
            Thread validationThread = new Thread(() -> {
                HookValidation validation = validateCommitMessages(request);
                Platform.runLater(() -> {
                    okButton.setDisable(false);
                    if (validation.errorMessage() != null) {
                        cancelButton.setDisable(false);
                        showHookError(validation.errorMessage(), dialog);
                        return;
                    }
                    appConfig.addCommitMessageHistory(request.message());
                    dialog.setResult(request);
                    dialog.close();
                });
            }, "commit-message-hook-validation");
            validationThread.setDaemon(true);
            validationThread.start();
        });
        dialog.setResultConverter(button -> null);
        WindowRectangle rectangle = appConfig.getWindowRectangle(WINDOW_NAME);
        if (rectangle != null) {
            dialog.setX(rectangle.x());
            dialog.setY(rectangle.y());
            dialog.setWidth(rectangle.width());
            dialog.setHeight(rectangle.height());
        } else {
            dialog.setWidth(760);
            dialog.setHeight(520);
        }
        dialog.setOnHiding(event -> appConfig.setWindowRectangle(WINDOW_NAME,
                dialog.getX(), dialog.getY(), dialog.getWidth(), dialog.getHeight()));
        dialog.setOnShown(event -> Platform.runLater(messageInput::requestFocus));
        return dialog.showAndWait();
    }

    private String loadAmendMessage() {
        ArrayList<String> messages = new ArrayList<>();
        for (RepositoryInfo repository : repositories) {
            String message = readCommitEditMessage(repository.getFullPath());
            if (repositories.size() == 1) {
                return message;
            }
            messages.add("[ " + repository.getDirectory() + " ]\n\n" + message);
        }
        return String.join("\n---\n\n", messages);
    }

    private String readCommitEditMessage(Path repositoryDirectory) {
        Path messageFile = repositoryDirectory.resolve(".git").resolve("COMMIT_EDITMSG");
        try {
            return Files.exists(messageFile) ? Files.readString(messageFile, StandardCharsets.UTF_8) : "";
        } catch (IOException exception) {
            return "";
        }
    }

    private HookValidation validateCommitMessages(CommitRequest request) {
        for (RepositoryInfo repository : repositories) {
            Path repositoryDirectory = repository.getFullPath();
            String message = request.amend() && !request.editMessage()
                    ? readCommitEditMessage(repositoryDirectory) : request.message();
            HookValidation validation = runCommitMessageHook(repositoryDirectory, message);
            if (validation.errorMessage() != null) {
                return new HookValidation(repository.getDirectory() + ":\n" + validation.errorMessage());
            }
        }
        return new HookValidation(null);
    }

    private HookValidation runCommitMessageHook(Path repositoryDirectory, String message) {
        Path messageFile = null;
        try {
            String gitExecutable = appConfig.getProgramPath("git");
            if (gitExecutable.isBlank()) {
                return new HookValidation("Git executable path is not configured.");
            }
            messageFile = Files.createTempFile("commit-message-", ".txt");
            Files.writeString(messageFile, message, StandardCharsets.UTF_8);
            Process process = new ProcessBuilder(gitExecutable, "hook", "run", "--ignore-missing", "commit-msg", "--",
                    messageFile.toAbsolutePath().toString())
                    .directory(repositoryDirectory.toFile())
                    .redirectErrorStream(true)
                    .start();
            String output = new String(process.getInputStream().readAllBytes(), StandardCharsets.UTF_8);
            int exitCode = process.waitFor();
            return exitCode == 0 ? new HookValidation(null)
                    : new HookValidation(output.isBlank() ? "commit-msg hook failed." : output.trim());
        } catch (IOException exception) {
            return new HookValidation(exception.getMessage());
        } catch (InterruptedException exception) {
            Thread.currentThread().interrupt();
            return new HookValidation("Commit message validation was interrupted.");
        } finally {
            if (messageFile != null) {
                try {
                    Files.deleteIfExists(messageFile);
                } catch (IOException ignored) {
                    // The operating system will clean up the temporary file later.
                }
            }
        }
    }

    private void showHookError(String message, Dialog<?> dialog) {
        Alert alert = new Alert(Alert.AlertType.ERROR);
        alert.initOwner(dialog.getDialogPane().getScene().getWindow());
        alert.setTitle("Commit message validation failed");
        alert.setHeaderText(null);
        alert.setContentText(message);
        UiFontSize.apply(alert.getDialogPane(), appConfig);
        alert.showAndWait();
    }

    private static String summarizeMessage(String message) {
        String singleLine = message.replaceAll("\\s+", " ").strip();
        return singleLine.length() <= HISTORY_DISPLAY_LENGTH
                ? singleLine : singleLine.substring(0, HISTORY_DISPLAY_LENGTH) + "…";
    }

    public record CommitRequest(String message, boolean amend, boolean editMessage) {
        public CommitRequest {
            message = Objects.requireNonNull(message, "message");
        }
    }

    private record HookValidation(String errorMessage) {
    }
}
