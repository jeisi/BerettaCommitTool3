package com.slmails.jeisi;

import javafx.collections.FXCollections;
import javafx.fxml.FXMLLoader;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.SelectionMode;
import javafx.scene.control.TableView;
import javafx.stage.Stage;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.testfx.api.FxRobot;
import org.testfx.framework.junit5.ApplicationExtension;
import org.testfx.framework.junit5.Start;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

@ExtendWith(ApplicationExtension.class)
class MainWindowStatusButtonsTest {
    private MainWindowController controller;

    @Start
    void start(Stage stage) throws Exception {
        FXMLLoader loader = new FXMLLoader(App.class.getResource("/com/slmails/jeisi/main-window.fxml"));
        loader.setControllerFactory(type -> {
            if (type == MainWindowController.class) {
                return new MainWindowController(new AppConfig(null));
            }
            if (type == BranchTabController.class) {
                return new BranchTabController();
            }
            throw new IllegalArgumentException("Unsupported FXML controller: " + type.getName());
        });
        Scene scene = new Scene(loader.load(), 900, 600);
        controller = loader.getController();
        stage.setScene(scene);
        stage.show();
    }

    @Test
    void updatesAddAndRestoreButtonVisibilityFromStatusSelection(FxRobot robot) {
        Button addButton = controller.getAddStatusButton();
        Button restoreButton = controller.getRestoreStatusButton();
        TableView<StatusInfo> statusTable = controller.getStatusTable();

        assertEquals("+", addButton.getText());
        assertNotNull(addButton.getTooltip());
        assertEquals("git add <selected file(s)>", addButton.getTooltip().getText());
        assertFalse(addButton.isVisible());
        assertFalse(addButton.isManaged());

        assertEquals("-", restoreButton.getText());
        assertNotNull(restoreButton.getTooltip());
        assertEquals("git restore --staged <selected file(s)>", restoreButton.getTooltip().getText());
        assertFalse(restoreButton.isVisible());
        assertFalse(restoreButton.isManaged());

        assertEquals(SelectionMode.MULTIPLE, statusTable.getSelectionModel().getSelectionMode());

        StatusInfo yModified = new StatusInfo(' ', 'M', "y-modified.txt", ".");
        StatusInfo yDeleted = new StatusInfo(' ', 'D', "y-deleted.txt", ".");
        StatusInfo yUntracked = new StatusInfo('?', '?', "y-untracked.txt", ".");
        StatusInfo yIgnored = new StatusInfo('!', '!', "y-ignored.txt", ".");
        StatusInfo xModified = new StatusInfo('M', ' ', "x-modified.txt", ".");
        StatusInfo xAdded = new StatusInfo('A', ' ', "x-added.txt", ".");
        StatusInfo xDeleted = new StatusInfo('D', ' ', "x-deleted.txt", ".");
        StatusInfo bothModified = new StatusInfo('M', 'M', "both-modified.txt", ".");

        robot.interact(() -> statusTable.setItems(FXCollections.observableArrayList(
                List.of(yModified, yDeleted, yUntracked, yIgnored, xModified, xAdded, xDeleted, bothModified))));

        // All Y in {M, D, ?, !} -> '+' visible, '-' hidden
        robot.interact(() -> {
            statusTable.getSelectionModel().clearSelection();
            statusTable.getSelectionModel().selectIndices(0, 1, 2, 3);
        });
        assertTrue(addButton.isVisible());
        assertTrue(addButton.isManaged());
        assertFalse(restoreButton.isVisible());
        assertFalse(restoreButton.isManaged());

        // All X in {M, A, D} -> '-' visible, '+' hidden
        robot.interact(() -> {
            statusTable.getSelectionModel().clearSelection();
            statusTable.getSelectionModel().selectIndices(4, 5, 6);
        });
        assertFalse(addButton.isVisible());
        assertFalse(addButton.isManaged());
        assertTrue(restoreButton.isVisible());
        assertTrue(restoreButton.isManaged());

        // Both X=M and Y=M -> both visible
        robot.interact(() -> {
            statusTable.getSelectionModel().clearSelection();
            statusTable.getSelectionModel().selectIndices(7);
        });
        assertTrue(addButton.isVisible());
        assertTrue(restoreButton.isVisible());

        // Mixed addable and non-addable / restorable and non-restorable -> both hidden
        robot.interact(() -> {
            statusTable.getSelectionModel().clearSelection();
            statusTable.getSelectionModel().selectIndices(0, 4);
        });
        assertFalse(addButton.isVisible());
        assertFalse(restoreButton.isVisible());

        // Unselected -> both hidden
        robot.interact(() -> statusTable.getSelectionModel().clearSelection());
        assertFalse(addButton.isVisible());
        assertFalse(restoreButton.isVisible());
    }
}
