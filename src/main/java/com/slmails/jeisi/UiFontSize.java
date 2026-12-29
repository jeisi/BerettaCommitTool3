package com.slmails.jeisi;

import javafx.scene.Parent;

/** Applies the configured application font size to a window or dialog root. */
public final class UiFontSize {
    private UiFontSize() {
    }

    public static void apply(Parent root, AppConfig appConfig) {
        if (root == null) throw new IllegalArgumentException("root must not be null");
        if (appConfig == null) throw new IllegalArgumentException("appConfig must not be null");
        apply(root, appConfig.getPreferences().fontSize());
    }

    public static void apply(Parent root, Double fontSize) {
        if (root == null) throw new IllegalArgumentException("root must not be null");
        root.setStyle(fontSize == null ? "" : "-fx-font-size: " + fontSize + "pt;");
    }
}
